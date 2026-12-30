/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.service.impl;

import org.bahmni.module.dedup.api.constants.MergeConstants;
import ca.uhn.fhir.rest.server.exceptions.ForbiddenOperationException;
import ca.uhn.fhir.rest.server.exceptions.InvalidRequestException;
import ca.uhn.fhir.rest.server.exceptions.ResourceNotFoundException;
import ca.uhn.fhir.rest.server.exceptions.ResourceVersionConflictException;
import ca.uhn.fhir.rest.server.exceptions.UnprocessableEntityException;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.bahmni.module.dedup.api.context.ModuleContext;
import org.bahmni.module.dedup.api.dao.MergeTransactionLogDao;
import org.bahmni.module.dedup.api.model.MergeStepStatus;
import org.bahmni.module.dedup.api.model.MergeTransactionLog;
import org.bahmni.module.dedup.api.service.BahmniPatientMergeOrchestrator;
import org.bahmni.module.dedup.api.service.PatientMergeService;
import org.bahmni.module.dedup.api.spi.MergeHandlerContext;
import org.bahmni.module.dedup.api.spi.PatientMergeHandler;
import org.openmrs.Patient;
import org.openmrs.User;
import org.openmrs.api.PatientService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Component("bahmniPatientMergeOrchestrator")
public class BahmniPatientMergeOrchestratorImpl implements BahmniPatientMergeOrchestrator {
	
	private final Log log = LogFactory.getLog(this.getClass());
	
	private final PatientService patientService;
	
	private final MergeTransactionLogDao mergeTransactionLogDao;
	
	private final ModuleContext moduleContext;
	
	private final PatientMergeService patientMergeService;
	
	private final List<PatientMergeHandler> handlers;
	
	@Autowired
	public BahmniPatientMergeOrchestratorImpl(PatientService patientService, MergeTransactionLogDao mergeTransactionLogDao,
	    ModuleContext moduleContext, PatientMergeService patientMergeService, List<PatientMergeHandler> handlers) {
		this.patientService = patientService;
		this.patientMergeService = patientMergeService;
		this.mergeTransactionLogDao = mergeTransactionLogDao;
		this.moduleContext = moduleContext;
		this.handlers = handlers.stream().sorted(Comparator.comparingInt(Ordered::getOrder)).collect(Collectors.toList());
	}
	
	@Override
	public MergeTransactionLog merge(String retainedPatientUuid, String mergedPatientUuid) {
		if (!moduleContext.hasPrivilege(MergeConstants.MERGE_PATIENTS_PRIVILEGE)) {
			log.warn(String.format(MergeConstants.LOG_PRIVILEGE_DENIED, moduleContext.getAuthenticatedUser(),
			    MergeConstants.MERGE_PATIENTS_PRIVILEGE));
			throw new ForbiddenOperationException(MergeConstants.ERR_INSUFFICIENT_PRIVILEGE);
		}
		Patient retained = requireActivePatient(retainedPatientUuid, MergeConstants.PARAM_TARGET_PATIENT);
		Patient merged = requireActivePatient(mergedPatientUuid, MergeConstants.PARAM_SOURCE_PATIENT);
		if (retained.getPatientId().equals(merged.getPatientId())) {
			throw new InvalidRequestException(MergeConstants.ERR_SAME_PATIENT);
		}
		rejectIfInActiveMerge(retained);
		rejectIfInActiveMerge(merged);
		
		User requester = moduleContext.getAuthenticatedUser();
		MergeTransactionLog transaction = mergeTransactionLogDao.create(requester, retained, merged);
		String transactionId = transaction.getUuid();
		MergeHandlerContext context = new MergeHandlerContext(retained, merged, transactionId, requester);
		
		validateBeforeMerging(transactionId, retained, merged);
		mergePatientsAcrossSystems(transactionId, context);
		mergeTransactionLogDao.markCompleted(transactionId);
		return mergeTransactionLogDao.getByUuid(transactionId);
	}
	
	private void validateBeforeMerging(String transactionId, Patient retained, Patient merged) {
		try {
			patientMergeService.validateMerge(retained, merged);
		}
		catch (RuntimeException e) {
			String reason = e.getMessage() == null ? e.getClass().getName() : e.getMessage();
			log.warn("Merge " + transactionId + " rejected by validation: " + reason);
			mergeTransactionLogDao.recordHandlerResult(transactionId, MergeConstants.SYSTEM_VALIDATION,
			    MergeStepStatus.FAILED, reason);
			mergeTransactionLogDao.markFailed(transactionId);
			throw new InvalidRequestException(reason, e);
		}
	}
	
	private void mergePatientsAcrossSystems(String transactionId, MergeHandlerContext context) {
		boolean markedInProgress = false;
		for (PatientMergeHandler handler : handlers) {
			try {
				log.info(String.format(MergeConstants.LOG_HANDLER_STARTED, transactionId, handler.getSystem()));
				String info = handler.merge(context);
				mergeTransactionLogDao.recordHandlerResult(transactionId, handler.getSystem(), MergeStepStatus.SUCCESS,
				    info);
				log.info(String.format(MergeConstants.LOG_HANDLER_SUCCEEDED, transactionId, handler.getSystem(), info));
			}
			catch (RuntimeException e) {
				log.error("Merge " + transactionId + " failed in '" + handler.getSystem() + "'", e);
				recordFailure(transactionId, handler, e);
				throw new UnprocessableEntityException(
				        String.format(MergeConstants.ERR_MERGE_FAILED, transactionId, handler.getSystem(), e.getMessage()),
				        e);
			}
			if (!markedInProgress) {
				mergeTransactionLogDao.markInProgress(transactionId);
				markedInProgress = true;
			}
		}
	}
	
	private void recordFailure(String transactionId, PatientMergeHandler failed, RuntimeException cause) {
		mergeTransactionLogDao.recordHandlerResult(transactionId, failed.getSystem(), MergeStepStatus.FAILED,
		    cause.getMessage() == null ? cause.getClass().getName() : cause.getMessage());
		mergeTransactionLogDao.markFailed(transactionId);
	}
	
	private Patient requireActivePatient(String uuid, String role) {
		if (StringUtils.isBlank(uuid)) {
			throw new InvalidRequestException(String.format(MergeConstants.ERR_PATIENT_PARAMETER_REQUIRED, role));
		}
		Patient patient = patientService.getPatientByUuid(uuid);
		if (patient == null) {
			throw new ResourceNotFoundException(String.format(MergeConstants.ERR_PATIENT_NOT_FOUND, uuid));
		}
		if (Boolean.TRUE.equals(patient.getVoided())) {
			throw new InvalidRequestException(String.format(MergeConstants.ERR_PATIENT_VOIDED, uuid));
		}
		return patient;
	}
	
	private void rejectIfInActiveMerge(Patient patient) {
		MergeTransactionLog active = mergeTransactionLogDao.findActiveMergeByPatient(patient);
		if (active != null) {
			throw new ResourceVersionConflictException(
			        String.format(MergeConstants.ERR_PATIENT_IN_ACTIVE_MERGE, patient.getUuid(), active.getUuid()));
		}
	}
}
