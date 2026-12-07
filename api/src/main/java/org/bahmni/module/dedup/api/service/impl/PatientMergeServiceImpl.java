/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.service.impl;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.bahmni.module.dedup.api.service.PatientMergeService;
import org.openmrs.Allergies;
import org.openmrs.Allergy;
import org.openmrs.Condition;
import org.openmrs.Encounter;
import org.openmrs.MedicationDispense;
import org.openmrs.Obs;
import org.openmrs.Order;
import org.openmrs.PatientProgram;
import org.openmrs.Patient;
import org.openmrs.Visit;
import org.openmrs.api.APIException;
import org.openmrs.api.ConditionService;
import org.openmrs.api.EncounterService;
import org.openmrs.api.MedicationDispenseService;
import org.openmrs.api.ObsService;
import org.openmrs.api.PatientService;
import org.openmrs.api.PersonService;
import org.openmrs.api.ProgramWorkflowService;
import org.openmrs.api.VisitService;
import org.openmrs.api.context.Context;
import org.openmrs.parameter.EncounterSearchCriteria;
import org.openmrs.parameter.EncounterSearchCriteriaBuilder;
import org.openmrs.parameter.MedicationDispenseCriteria;
import org.openmrs.parameter.MedicationDispenseCriteriaBuilder;
import org.openmrs.person.PersonMergeLog;
import org.openmrs.person.PersonMergeLogData;
import org.openmrs.serialization.SerializationException;
import org.openmrs.util.PrivilegeConstants;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service("bahmniPatientMergeService")
@Transactional
public class PatientMergeServiceImpl implements PatientMergeService {
	
	private Log log = LogFactory.getLog(this.getClass());
	
	private final PatientService patientService;
	
	private final PersonService personService;
	
	@Autowired
	public PatientMergeServiceImpl(PatientService patientService, PersonService personService) {
		this.patientService = patientService;
		this.personService = personService;
	}
	
	@Override
	public void mergePatients(Patient preferred, Patient notPreferred) throws APIException, SerializationException {
		log.debug(
		    "Merging patients: (preferred)" + preferred.getPatientId() + ", (notPreferred) " + notPreferred.getPatientId());
		if (preferred.getPatientId().equals(notPreferred.getPatientId())) {
			log.debug("Merge operation cancelled: Cannot merge user" + preferred.getPatientId() + " to self");
			throw new APIException("Patient.merge.cancelled", new Object[] { preferred.getPatientId() });
		}
		requireNoActiveOrderOfSameType(preferred, notPreferred);
		PersonMergeLogData mergedData = new PersonMergeLogData();
		mergeVisits(preferred, notPreferred, mergedData);
		mergeEncounters(preferred, notPreferred, mergedData);
		mergeProgramEnrolments(preferred, notPreferred, mergedData);
		mergeObservationsNotContainedInEncounters(preferred, notPreferred, mergedData);
		mergeConditions(preferred, notPreferred, mergedData);
		mergeAllergies(preferred, notPreferred, mergedData);
		mergeMedicationDispenses(preferred, notPreferred, mergedData);
		
		patientService.voidPatient(notPreferred, "Merged with patient #" + preferred.getPatientId());
		
		personService.voidPerson(notPreferred,
		    "The patient corresponding to this person has been voided and Merged with patient #" + preferred.getPatientId());
		
		preferred = patientService.savePatient(preferred);
		
		PersonMergeLog personMergeLog = new PersonMergeLog();
		personMergeLog.setWinner(preferred);
		personMergeLog.setLoser(notPreferred);
		personMergeLog.setPersonMergeLogData(mergedData);
		personService.savePersonMergeLog(personMergeLog);
	}
	
	private void mergeProgramEnrolments(Patient preferred, Patient notPreferred, PersonMergeLogData mergedData) {
		ProgramWorkflowService programService = Context.getProgramWorkflowService();
		for (PatientProgram pp : programService.getPatientPrograms(notPreferred, null, null, null, null, null, false)) {
			if (!pp.getVoided()) {
				pp.setPatient(preferred);
				log.debug("Moving patientProgram " + pp.getPatientProgramId() + " to " + preferred.getPatientId());
				PatientProgram persisted = programService.savePatientProgram(pp);
				mergedData.addMovedProgram(persisted.getUuid());
			}
		}
	}
	
	private void mergeVisits(Patient preferred, Patient notPreferred, PersonMergeLogData mergedData) {
		VisitService visitService = Context.getVisitService();
		for (Visit visit : visitService.getVisitsByPatient(notPreferred, true, true)) {
			log.debug("Merging visit " + visit.getVisitId() + " to " + preferred.getPatientId());
			visit.setPatient(preferred);
			Visit persisted = visitService.saveVisit(visit);
			mergedData.addMovedVisit(persisted.getUuid());
		}
	}
	
	private void mergeEncounters(Patient preferred, Patient notPreferred, PersonMergeLogData mergedData) {
		EncounterService encounterService = Context.getEncounterService();
		EncounterSearchCriteria criteria = new EncounterSearchCriteriaBuilder().setIncludeVoided(true)
		        .setPatient(notPreferred).createEncounterSearchCriteria();
		for (Encounter encounter : encounterService.getEncounters(criteria)) {
			encounter.setPatient(preferred);
			log.debug("Merging encounter " + encounter.getEncounterId() + " to " + preferred.getPatientId());
			Encounter persisted = encounterService.saveEncounter(encounter);
			mergedData.addMovedEncounter(persisted.getUuid());
		}
	}
	
	private void mergeObservationsNotContainedInEncounters(Patient preferred, Patient notPreferred,
	        PersonMergeLogData mergedData) {
		ObsService obsService = Context.getObsService();
		for (Obs obs : obsService.getObservationsByPerson(notPreferred)) {
			if (obs.getEncounter() == null && !obs.getVoided()) {
				obs.setPerson(preferred);
				Obs persisted = obsService.saveObs(obs, "Merged from patient #" + notPreferred.getPatientId());
				mergedData.addMovedIndependentObservation(persisted.getUuid());
			}
		}
	}
	
	private void mergeConditions(Patient preferred, Patient notPreferred, PersonMergeLogData mergedData) {
		ConditionService conditionService = Context.getConditionService();
		for (Condition condition : conditionService.getAllConditions(notPreferred)) {
			condition.setPatient(preferred);
			log.debug("Merging condition " + condition.getConditionId() + " to " + preferred.getPatientId());
			Condition persisted = conditionService.saveCondition(condition);
			mergedData.addMovedCondition(persisted.getUuid());
		}
	}
	
	private void mergeAllergies(Patient preferred, Patient notPreferred, PersonMergeLogData mergedData) {
		Allergies preferredAllergies;
		Allergies notPreferredAllergies;
		try {
			Context.addProxyPrivilege(PrivilegeConstants.GET_ALLERGIES);
			preferredAllergies = patientService.getAllergies(preferred);
			notPreferredAllergies = patientService.getAllergies(notPreferred);
		}
		finally {
			Context.removeProxyPrivilege(PrivilegeConstants.GET_ALLERGIES);
		}
		for (Allergy allergy : notPreferredAllergies) {
			if (preferredAllergies.containsAllergen(allergy)) {
				log.debug("Skipping allergy " + allergy.getAllergyId() + "; preferred patient " + preferred.getPatientId()
				        + " already has the same allergen");
				continue;
			}
			allergy.setPatient(preferred);
			log.debug("Merging allergy " + allergy.getAllergyId() + " to " + preferred.getPatientId());
			patientService.saveAllergy(allergy);
			mergedData.addMovedAllergy(allergy.getUuid());
		}
	}
	
	private void mergeMedicationDispenses(Patient preferred, Patient notPreferred, PersonMergeLogData mergedData) {
		MedicationDispenseService medicationDispenseService = Context.getMedicationDispenseService();
		MedicationDispenseCriteria criteria = new MedicationDispenseCriteriaBuilder().setPatient(notPreferred).build();
		for (MedicationDispense medicationDispense : medicationDispenseService.getMedicationDispenseByCriteria(criteria)) {
			medicationDispense.setPatient(preferred);
			log.debug("Merging medication dispense " + medicationDispense.getMedicationDispenseId() + " to "
			        + preferred.getPatientId());
			MedicationDispense persisted = medicationDispenseService.saveMedicationDispense(medicationDispense);
			mergedData.addMovedMedicationDispense(persisted.getUuid());
		}
	}
	
	private void requireNoActiveOrderOfSameType(Patient patient1, Patient patient2) {
		String messageKey = "Patient.merge.cannotHaveSameTypeActiveOrders";
		List<Order> ordersByPatient1 = Context.getOrderService().getAllOrdersByPatient(patient1);
		List<Order> ordersByPatient2 = Context.getOrderService().getAllOrdersByPatient(patient2);
		ordersByPatient1.forEach((Order order1) -> ordersByPatient2.forEach((Order order2) -> {
			if (order1.isActive() && order2.isActive() && order1.getOrderType().equals(order2.getOrderType())) {
				Object[] parameters = { patient1.getPatientId(), patient2.getPatientId(), order1.getOrderType() };
				String message = Context.getMessageSourceService().getMessage(messageKey, parameters, Context.getLocale());
				log.debug(message);
				throw new APIException(message);
			}
		}));
	}
}
