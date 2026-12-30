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
import org.bahmni.module.dedup.api.constants.MergeConstants;
import org.bahmni.module.dedup.api.context.ModuleContext;
import org.bahmni.module.dedup.api.model.ParticipantMergeLog;
import org.bahmni.module.dedup.api.model.ParticipantMergeLogData;
import org.bahmni.module.dedup.api.service.ParticipantMergeLogService;
import org.bahmni.module.dedup.api.service.PatientMergeService;
import org.bahmni.module.dedup.api.spi.PatientMergeContext;
import org.bahmni.module.dedup.api.spi.PatientMergeParticipant;
import org.openmrs.Allergies;
import org.openmrs.Allergy;
import org.openmrs.Condition;
import org.openmrs.Encounter;
import org.openmrs.MedicationDispense;
import org.openmrs.Obs;
import org.openmrs.Order;
import org.openmrs.Person;
import org.openmrs.PatientIdentifier;
import org.openmrs.PatientProgram;
import org.openmrs.Patient;
import org.openmrs.PersonAddress;
import org.openmrs.PersonAttribute;
import org.openmrs.PersonName;
import org.openmrs.Relationship;
import org.openmrs.Visit;
import org.openmrs.api.APIException;
import org.openmrs.api.ConditionService;
import org.openmrs.api.EncounterService;
import org.openmrs.api.MedicationDispenseService;
import org.openmrs.api.ObsService;
import org.openmrs.api.PatientService;
import org.openmrs.api.PersonService;
import org.openmrs.User;
import org.openmrs.api.ProgramWorkflowService;
import org.openmrs.api.UserService;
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
import org.openmrs.util.UuidUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service("bahmniPatientMergeService")
@Transactional
public class PatientMergeServiceImpl implements PatientMergeService {
	
	private Log log = LogFactory.getLog(this.getClass());
	
	private final PatientService patientService;
	
	private final PersonService personService;
	
	private final List<PatientMergeParticipant> mergeParticipants;
	
	private final ParticipantMergeLogService participantMergeLogService;
	
	private final ModuleContext moduleContext;
	
	@Autowired
	public PatientMergeServiceImpl(PatientService patientService, PersonService personService,
	    List<PatientMergeParticipant> mergeParticipants, ParticipantMergeLogService participantMergeLogService,
	    ModuleContext moduleContext) {
		this.patientService = patientService;
		this.personService = personService;
		this.mergeParticipants = mergeParticipants;
		this.participantMergeLogService = participantMergeLogService;
		this.moduleContext = moduleContext;
	}
	
	@Override
	@Transactional(readOnly = true)
	public void validateMerge(Patient preferred, Patient notPreferred) throws APIException {
		if (preferred.getPatientId().equals(notPreferred.getPatientId())) {
			throw new APIException("Patient.merge.cancelled", new Object[] { preferred.getPatientId() });
		}
		if (isSameTypeActiveOrderCheckEnabled()) {
			requireNoActiveOrderOfSameType(preferred, notPreferred);
		}
		
		Map<PatientMergeParticipant, PatientMergeContext> contexts = new LinkedHashMap<>();
		for (PatientMergeParticipant participant : mergeParticipants) {
			contexts.put(participant, new PatientMergeContext(preferred, notPreferred));
		}
		invokeParticipantValidation(contexts);
	}
	
	@Override
	public void mergePatients(Patient preferred, Patient notPreferred) throws APIException, SerializationException {
		mergePatients(preferred, notPreferred, Collections.emptyList());
	}
	
	@Override
	public void mergePatients(Patient preferred, Patient notPreferred, List<String> attributesToIgnore)
	        throws APIException, SerializationException {
		log.debug(
		    "Merging patients: (preferred)" + preferred.getPatientId() + ", (notPreferred) " + notPreferred.getPatientId());
		if (preferred.getPatientId().equals(notPreferred.getPatientId())) {
			log.debug("Merge operation cancelled: Cannot merge user" + preferred.getPatientId() + " to self");
			throw new APIException("Patient.merge.cancelled", new Object[] { preferred.getPatientId() });
		}
		PersonMergeLogData mergedData = new PersonMergeLogData();
		
		Map<PatientMergeParticipant, PatientMergeContext> contexts = new LinkedHashMap<>();
		for (PatientMergeParticipant participant : mergeParticipants) {
			contexts.put(participant, new PatientMergeContext(preferred, notPreferred));
		}
		
		invokeParticipantPreMerge(contexts);
		
		mergeVisits(preferred, notPreferred, mergedData);
		mergeEncounters(preferred, notPreferred, mergedData);
		mergeProgramEnrolments(preferred, notPreferred, mergedData);
		mergeRelationships(preferred, notPreferred, mergedData);
		mergeObservationsNotContainedInEncounters(preferred, notPreferred, mergedData);
		mergeConditions(preferred, notPreferred, mergedData);
		mergeAllergies(preferred, notPreferred, mergedData);
		mergeMedicationDispenses(preferred, notPreferred, mergedData);
		mergeIdentifiers(preferred, notPreferred, mergedData);
		mergeNames(preferred, notPreferred, mergedData);
		mergeAddresses(preferred, notPreferred, mergedData);
		mergePersonAttributes(preferred, notPreferred, mergedData, attributesToIgnore);
		mergeGenderInformation(preferred, notPreferred, mergedData);
		mergeDateOfBirth(preferred, notPreferred, mergedData);
		mergeDateOfDeath(preferred, notPreferred, mergedData);
		
		patientService.voidPatient(notPreferred, "Merged with patient #" + preferred.getPatientId());
		
		personService.voidPerson(notPreferred,
		    "The patient corresponding to this person has been voided and Merged with patient #" + preferred.getPatientId());
		
		changeUserAssociations(preferred, notPreferred, mergedData);
		
		choosePreferredIdentifier(preferred);
		Context.flushSession();
		
		invokeParticipantOnCoreMerge(contexts);
		
		preferred = patientService.savePatient(preferred);
		
		PersonMergeLog personMergeLog = new PersonMergeLog();
		personMergeLog.setWinner(preferred);
		personMergeLog.setLoser(notPreferred);
		personMergeLog.setPersonMergeLogData(mergedData);
		personService.savePersonMergeLog(personMergeLog);
		
		ParticipantMergeLogData participantData = new ParticipantMergeLogData();
		contexts.forEach((participant, context) -> participantData.addParticipantData(participant.getName(),
		    context.getParticipantMergeData()));
		ParticipantMergeLog participantMergeLog = new ParticipantMergeLog();
		participantMergeLog.setWinner(preferred);
		participantMergeLog.setLoser(notPreferred);
		participantMergeLog.setParticipantMergeLogData(participantData);
		participantMergeLogService.save(participantMergeLog);
	}
	
	private void changeUserAssociations(Patient preferred, Person notPreferred, PersonMergeLogData mergedData) {
		UserService userService = Context.getUserService();
		List<User> users = userService.getUsersByPerson(notPreferred, true);
		for (User user : users) {
			user.setPerson(preferred);
			User persisted = userService.saveUser(user);
			mergedData.addMovedUser(persisted.getUuid());
		}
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
	
	private String relationshipHash(Relationship rel, Person primary) {
		boolean isA = rel.getPersonA().equals(primary);
		return rel.getRelationshipType().getRelationshipTypeId().toString() + (isA ? "A" : "B")
		        + (isA ? rel.getPersonB().getPersonId().toString() : rel.getPersonA().getPersonId().toString());
	}
	
	private void mergeRelationships(Patient preferred, Patient notPreferred, PersonMergeLogData mergedData) {
		Set<String> existingRelationships = new HashSet<>();
		for (Relationship rel : personService.getRelationshipsByPerson(preferred)) {
			existingRelationships.add(relationshipHash(rel, preferred));
		}
		for (Relationship rel : personService.getRelationshipsByPerson(notPreferred)) {
			if (!rel.getVoided()) {
				boolean personAisPreferred = rel.getPersonA().equals(preferred);
				boolean personAisNotPreferred = rel.getPersonA().equals(notPreferred);
				boolean personBisPreferred = rel.getPersonB().equals(preferred);
				boolean personBisNotPreferred = rel.getPersonB().equals(notPreferred);
				String relHash = relationshipHash(rel, notPreferred);
				
				if ((personAisPreferred && personBisNotPreferred) || (personBisPreferred && personAisNotPreferred)) {
					personService.voidRelationship(rel, "person " + (personAisNotPreferred ? "A" : "B")
					        + " was merged to person " + (personAisPreferred ? "A" : "B"));
				} else if (existingRelationships.contains(relHash)) {
					personService.voidRelationship(rel,
					    "person " + (personAisNotPreferred ? "A" : "B") + " was merged and a relationship already exists");
				} else {
					Relationship tmpRel = rel.copy();
					if (personAisNotPreferred) {
						tmpRel.setPersonA(preferred);
					}
					if (personBisNotPreferred) {
						tmpRel.setPersonB(preferred);
					}
					log.debug("Copying relationship " + rel.getRelationshipId() + " to " + preferred.getPatientId());
					Relationship persisted = personService.saveRelationship(tmpRel);
					mergedData.addCreatedRelationship(persisted.getUuid());
					personService.voidRelationship(rel, "person " + (personAisNotPreferred ? "A" : "B")
					        + " was merged, relationship copied to #" + tmpRel.getRelationshipId());
					existingRelationships.add(relHash);
				}
				mergedData.addVoidedRelationship(rel.getUuid());
			}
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
	
	private void mergeIdentifiers(Patient preferred, Patient notPreferred, PersonMergeLogData mergedData) {
		for (PatientIdentifier pi : notPreferred.getActiveIdentifiers()) {
			PatientIdentifier tmpIdentifier = new PatientIdentifier();
			tmpIdentifier.setIdentifier(pi.getIdentifier());
			tmpIdentifier.setIdentifierType(pi.getIdentifierType());
			tmpIdentifier.setLocation(pi.getLocation());
			tmpIdentifier.setPatient(preferred);
			boolean found = false;
			for (PatientIdentifier preferredIdentifier : preferred.getIdentifiers()) {
				if (preferredIdentifier.getIdentifier() != null
				        && preferredIdentifier.getIdentifier().equals(tmpIdentifier.getIdentifier())
				        && preferredIdentifier.getIdentifierType() != null
				        && preferredIdentifier.getIdentifierType().equals(tmpIdentifier.getIdentifierType())) {
					found = true;
				}
			}
			if (!found) {
				tmpIdentifier.setIdentifierType(pi.getIdentifierType());
				tmpIdentifier.setCreator(Context.getAuthenticatedUser());
				tmpIdentifier.setDateCreated(new Date());
				tmpIdentifier.setVoided(false);
				tmpIdentifier.setVoidedBy(null);
				tmpIdentifier.setVoidReason(null);
				tmpIdentifier.setUuid(UuidUtil.newUuidString());
				tmpIdentifier.setPreferred(false);
				preferred.addIdentifier(tmpIdentifier);
				mergedData.addCreatedIdentifier(tmpIdentifier.getUuid());
				log.debug("Merging identifier " + tmpIdentifier.getIdentifier() + " to " + preferred.getPatientId());
			}
		}
	}
	
	private void mergeNames(Patient preferred, Patient notPreferred, PersonMergeLogData mergedData) {
		for (PersonName newName : notPreferred.getNames()) {
			boolean containsName = false;
			for (PersonName currentName : preferred.getNames()) {
				containsName = currentName.equalsContent(newName);
				if (containsName) {
					break;
				}
			}
			if (!containsName) {
				PersonName tmpName = constructTemporaryName(newName);
				preferred.addName(tmpName);
				mergedData.addCreatedName(tmpName.getUuid());
				log.debug("Merging name " + newName.getGivenName() + " to " + preferred.getPatientId());
			}
		}
	}
	
	private PersonName constructTemporaryName(PersonName newName) {
		PersonName tmpName = PersonName.newInstance(newName);
		tmpName.setPersonNameId(null);
		tmpName.setVoided(false);
		tmpName.setVoidedBy(null);
		tmpName.setVoidReason(null);
		tmpName.setPreferred(false);
		tmpName.setUuid(UuidUtil.newUuidString());
		return tmpName;
	}
	
	private void mergeAddresses(Patient preferred, Patient notPreferred, PersonMergeLogData mergedData)
	        throws SerializationException {
		for (PersonAddress newAddress : notPreferred.getAddresses()) {
			boolean containsAddress = false;
			for (PersonAddress currentAddress : preferred.getAddresses()) {
				containsAddress = currentAddress.equalsContent(newAddress);
				if (containsAddress) {
					break;
				}
			}
			if (!containsAddress) {
				PersonAddress tmpAddress = (PersonAddress) newAddress.clone();
				tmpAddress.setPersonAddressId(null);
				tmpAddress.setVoided(false);
				tmpAddress.setVoidedBy(null);
				tmpAddress.setVoidReason(null);
				tmpAddress.setPreferred(false);
				tmpAddress.setUuid(UuidUtil.newUuidString());
				preferred.addAddress(tmpAddress);
				mergedData.addCreatedAddress(tmpAddress.getUuid());
				log.debug("Merging address " + newAddress.getPersonAddressId() + " to " + preferred.getPatientId());
			}
		}
		
		// Commented out: person attributes are already merged by mergePersonAttributes()
		
		// for (PersonAttribute attr : notPreferred.getAttributes()) {
		// 	if (!attr.getVoided()) {
		// 		PersonAttribute tmpAttr = attr.copy();
		// 		tmpAttr.setPerson(null);
		// 		tmpAttr.setUuid(UuidUtil.newUuidString());
		// 		preferred.addAttribute(tmpAttr);
		// 		mergedData.addCreatedAttribute(tmpAttr.getUuid());
		// 	}
		// }
		//
		// Commented out: gender is already merged by mergeGenderInformation().
		//
		// mergedData.setPriorGender(preferred.getGender());
		// if (!"M".equals(preferred.getGender()) && !"F".equals(preferred.getGender())) {
		// 	preferred.setGender(notPreferred.getGender());
		// }
		//
		// Commented out: date of birth is already merged by mergeDateOfBirth().
		//
		// mergedData.setPriorDateOfBirth(preferred.getBirthdate());
		// mergedData.setPriorDateOfBirthEstimated(preferred.getBirthdateEstimated());
		// if (preferred.getBirthdate() == null
		//         || (preferred.getBirthdateEstimated() && !notPreferred.getBirthdateEstimated())) {
		// 	preferred.setBirthdate(notPreferred.getBirthdate());
		// 	preferred.setBirthdateEstimated(notPreferred.getBirthdateEstimated());
		// }
		//
		// Commented out: date of death, its estimated flag and the cause of death are already merged by
		// mergeDateOfDeath().
		//
		// mergedData.setPriorDateOfDeathEstimated(preferred.getDeathdateEstimated());
		// if (preferred.getDeathdateEstimated() == null) {
		// 	preferred.setDeathdateEstimated(notPreferred.getDeathdateEstimated());
		// }
		//
		// mergedData.setPriorDateOfDeath(preferred.getDeathDate());
		// if (preferred.getDeathDate() == null) {
		// 	preferred.setDeathDate(notPreferred.getDeathDate());
		// }
		//
		// if (preferred.getCauseOfDeath() != null) {
		// 	mergedData.setPriorCauseOfDeath(preferred.getCauseOfDeath().getUuid());
		// }
		// if (preferred.getCauseOfDeath() == null) {
		// 	preferred.setCauseOfDeath(notPreferred.getCauseOfDeath());
		// }
		//
		// Commented out: voiding the merged patient and person is already done in mergePatients() right
		// after all the merge steps.
		// //		patientService.voidPatient(notPreferred, "Merged with patient #" + preferred.getPatientId());
		// //
		// //		personService.voidPerson(notPreferred,
		// //		    "The patient corresponding to this person has been voided and Merged with patient #" + preferred.getPatientId());
		//
		// Commented out: user associations, the preferred identifier, the session flush and the save of
		// the preferred patient are already done in mergePatients(), after the participants'
		// onCoreMerged hook has run. Here they would run before the hook.
		// changeUserAssociations(preferred, notPreferred, mergedData);
		//
		// choosePreferredIdentifier(preferred);
		// Context.flushSession();
		// preferred = patientService.savePatient(preferred);
		//
		// Commented out: the PersonMergeLog is already saved once by mergePatients(); a second one would
		// record the same merge twice.
		// PersonMergeLog personMergeLog = new PersonMergeLog();
		// personMergeLog.setWinner(preferred);
		// personMergeLog.setLoser(notPreferred);
		// personMergeLog.setPersonMergeLogData(mergedData);
		// personService.savePersonMergeLog(personMergeLog);
	}
	
	private void mergePersonAttributes(Patient preferred, Patient notPreferred, PersonMergeLogData mergedData,
	        List<String> attributesToIgnore) {
		for (PersonAttribute attr : notPreferred.getAttributes()) {
			if (attributesToIgnore.contains(attr.getAttributeType().getName())) {
				continue;
			}
			if (!attr.getVoided()) {
				PersonAttribute tmpAttr = attr.copy();
				tmpAttr.setPerson(null);
				tmpAttr.setUuid(UuidUtil.newUuidString());
				preferred.addAttribute(tmpAttr);
				mergedData.addCreatedAttribute(tmpAttr.getUuid());
			}
		}
	}
	
	private void mergeGenderInformation(Patient preferred, Patient notPreferred, PersonMergeLogData mergedData) {
		mergedData.setPriorGender(preferred.getGender());
		if (!"M".equals(preferred.getGender()) && !"F".equals(preferred.getGender())) {
			preferred.setGender(notPreferred.getGender());
		}
	}
	
	private void mergeDateOfBirth(Patient preferred, Patient notPreferred, PersonMergeLogData mergedData) {
		mergedData.setPriorDateOfBirth(preferred.getBirthdate());
		mergedData.setPriorDateOfBirthEstimated(preferred.getBirthdateEstimated());
		if (preferred.getBirthdate() == null
		        || (preferred.getBirthdateEstimated() && !notPreferred.getBirthdateEstimated())) {
			preferred.setBirthdate(notPreferred.getBirthdate());
			preferred.setBirthdateEstimated(notPreferred.getBirthdateEstimated());
		}
	}
	
	private void mergeDateOfDeath(Patient preferred, Patient notPreferred, PersonMergeLogData mergedData) {
		mergedData.setPriorDateOfDeath(preferred.getDeathDate());
		if (preferred.getDeathDate() == null) {
			preferred.setDeathDate(notPreferred.getDeathDate());
		}
		
		if (preferred.getCauseOfDeath() != null) {
			mergedData.setPriorCauseOfDeath(preferred.getCauseOfDeath().getUuid());
		}
		if (preferred.getCauseOfDeath() == null) {
			preferred.setCauseOfDeath(notPreferred.getCauseOfDeath());
		}
	}
	
	private void choosePreferredIdentifier(Patient patient) {
		List<PatientIdentifier> active = patient.getActiveIdentifiers();
		if (!active.isEmpty() && active.stream().noneMatch(PatientIdentifier::getPreferred)) {
			active.get(0).setPreferred(true);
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
	
	private boolean isSameTypeActiveOrderCheckEnabled() {
		return Boolean.parseBoolean(
		    moduleContext.getPatientMergeConfig().get(MergeConstants.CONFIG_CANNOT_HAVE_SAME_TYPE_ACTIVE_ORDERS));
	}
	
	//Additional methods here
	
	private void invokeParticipantOnCoreMerge(Map<PatientMergeParticipant, PatientMergeContext> contexts) {
		contexts.forEach(PatientMergeParticipant::onCoreMerged);
	}
	
	private void invokeParticipantPreMerge(Map<PatientMergeParticipant, PatientMergeContext> contexts) {
		/**
		 * to be removed Sorting is not required, if Autowired by Spring. However if lookup is done directly
		 * from application ctx, like Context.getRegisteredComponents(class), then we should sort. e.g.
		 * AnnotationAwareOrderComparator.sort(mergeParticipants);
		 */
		contexts.forEach(PatientMergeParticipant::beforeCoreMerge);
	}
	
	private void invokeParticipantValidation(Map<PatientMergeParticipant, PatientMergeContext> contexts) {
		contexts.forEach(PatientMergeParticipant::validateMerge);
	}
}
