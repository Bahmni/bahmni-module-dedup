/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.fhir2.providers;

import org.bahmni.module.dedup.api.constants.MergeConstants;
import ca.uhn.fhir.rest.annotation.Operation;
import ca.uhn.fhir.rest.annotation.OperationParam;
import ca.uhn.fhir.rest.server.IResourceProvider;
import org.bahmni.module.dedup.api.model.MergeTransactionLog;
import org.bahmni.module.dedup.api.service.BahmniPatientMergeOrchestrator;
import org.bahmni.module.dedup.fhir2.mappers.PatientMergeMapper;
import org.hl7.fhir.instance.model.api.IBaseResource;
import org.hl7.fhir.r4.model.Parameters;
import org.hl7.fhir.r4.model.Patient;
import org.hl7.fhir.r4.model.Reference;
import org.openmrs.module.fhir2.api.FhirPatientService;
import org.openmrs.module.fhir2.api.annotations.R4Provider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component("bahmniPatientMergeProvider")
@R4Provider
public class PatientMergeResourceProvider implements IResourceProvider {
	
	private final BahmniPatientMergeOrchestrator orchestrator;
	
	private final FhirPatientService fhirPatientService;
	
	private final PatientMergeMapper mapper;
	
	@Autowired
	public PatientMergeResourceProvider(BahmniPatientMergeOrchestrator orchestrator, FhirPatientService fhirPatientService,
	    PatientMergeMapper mapper) {
		this.orchestrator = orchestrator;
		this.fhirPatientService = fhirPatientService;
		this.mapper = mapper;
	}
	
	@Override
	public Class<? extends IBaseResource> getResourceType() {
		return Patient.class;
	}
	
	@Operation(name = MergeConstants.OPERATION_MERGE, idempotent = false)
	public Parameters merge(
	        @OperationParam(name = MergeConstants.PARAM_SOURCE_PATIENT, min = 1, max = 1) Reference sourcePatient,
	        @OperationParam(name = MergeConstants.PARAM_TARGET_PATIENT, min = 1, max = 1) Reference targetPatient) {
		String sourceUuid = mapper.toPatientUuid(sourcePatient, MergeConstants.PARAM_SOURCE_PATIENT);
		String targetUuid = mapper.toPatientUuid(targetPatient, MergeConstants.PARAM_TARGET_PATIENT);
		
		MergeTransactionLog transaction = orchestrator.merge(targetUuid, sourceUuid);
		return mapper.toResponse(transaction.getUuid(), sourceUuid, targetUuid, fhirPatientService.get(targetUuid));
	}
}
