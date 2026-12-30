/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.service.impl;

import org.openmrs.GlobalProperty;
import org.bahmni.module.dedup.api.constants.MergeConstants;
import org.bahmni.module.dedup.api.service.PatientMergeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.hamcrest.BaseMatcher;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.openmrs.Allergen;
import org.openmrs.AllergenType;
import org.openmrs.Allergies;
import org.openmrs.Allergy;
import org.openmrs.CodedOrFreeText;
import org.openmrs.Concept;
import org.openmrs.Condition;
import org.openmrs.ConditionClinicalStatus;
import org.openmrs.Encounter;
import org.openmrs.MedicationDispense;
import org.openmrs.Obs;
import org.openmrs.Order;
import org.openmrs.OrderType;
import org.openmrs.Location;
import org.openmrs.Patient;
import org.openmrs.PatientIdentifier;
import org.openmrs.PatientIdentifierType;
import org.openmrs.Person;
import org.openmrs.PatientProgram;
import org.openmrs.PersonAddress;
import org.openmrs.PersonAttribute;
import org.openmrs.PersonAttributeType;
import org.openmrs.PersonName;
import org.openmrs.Relationship;
import org.openmrs.RelationshipType;
import org.openmrs.User;
import org.openmrs.Visit;
import org.openmrs.api.APIException;
import org.openmrs.api.EncounterService;
import org.openmrs.api.OrderService;
import org.openmrs.api.ConditionService;
import org.openmrs.api.MedicationDispenseService;
import org.openmrs.api.PatientService;
import org.openmrs.api.VisitService;
import org.openmrs.api.context.Context;
import org.openmrs.parameter.MedicationDispenseCriteria;
import org.openmrs.parameter.MedicationDispenseCriteriaBuilder;
import org.openmrs.person.PersonMergeLog;
import org.openmrs.person.PersonMergeLogData;
import org.openmrs.serialization.SerializationException;
import org.openmrs.serialization.SimpleXStreamSerializer;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.openmrs.util.OpenmrsConstants;
import org.openmrs.util.OpenmrsUtil;
import org.openmrs.util.PrivilegeConstants;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;

import java.lang.reflect.Field;
import java.util.*;
import java.util.stream.Collectors;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.openmrs.util.AddressMatcher.containsAddress;
import static org.openmrs.util.NameMatcher.containsFullName;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatientMergeServiceImplTest extends BaseModuleContextSensitiveTest {
	
	private static final String PATIENT_MERGE_XML = "org/openmrs/api/include/PatientServiceTest-mergePatients.xml";
	
	private static final String ENCOUNTERS_FOR_VISITS_XML = "org/openmrs/api/include/PersonServiceTest-encountersForVisits.xml";
	
	private static final String PATIENT_MERGE_OBS_WITH_GROUP_MEMBER = "org/openmrs/api/include/PatientServiceTest-mergePatientWithExistingObsHavingGroupMember.xml";
	
	private static final String MEDICATION_DISPENSE_XML = "org/openmrs/api/include/MedicationDispenseServiceTest-initialData.xml";
	
	private static final String PATIENT_RELATIONSHIPS_XML = "org/openmrs/api/include/PersonServiceTest-createRelationship.xml";
	
	private static final String USERS_WHO_ARE_PATIENTS_XML = "org/openmrs/api/include/PatientServiceTest-usersWhoArePatients.xml";
	
	private static final String[] MERGE_PRIVILEGES = { PrivilegeConstants.EDIT_PATIENTS, PrivilegeConstants.DELETE_PATIENTS,
	        PrivilegeConstants.EDIT_PERSONS, PrivilegeConstants.GET_PATIENTS, PrivilegeConstants.GET_CONCEPTS,
	        PrivilegeConstants.GET_GLOBAL_PROPERTIES, PrivilegeConstants.GET_LOCATIONS, PrivilegeConstants.GET_ORDERS,
	        PrivilegeConstants.GET_VISITS, PrivilegeConstants.EDIT_VISITS, PrivilegeConstants.GET_VISIT_ATTRIBUTE_TYPES,
	        PrivilegeConstants.GET_ENCOUNTERS, PrivilegeConstants.EDIT_ENCOUNTERS, PrivilegeConstants.GET_PATIENT_PROGRAMS,
	        PrivilegeConstants.EDIT_PATIENT_PROGRAMS, PrivilegeConstants.GET_RELATIONSHIPS,
	        PrivilegeConstants.EDIT_RELATIONSHIPS, PrivilegeConstants.DELETE_RELATIONSHIPS, PrivilegeConstants.GET_OBS,
	        PrivilegeConstants.EDIT_OBS, PrivilegeConstants.GET_CONDITIONS, PrivilegeConstants.EDIT_CONDITIONS,
	        PrivilegeConstants.EDIT_ALLERGIES, PrivilegeConstants.GET_MEDICATION_DISPENSE,
	        PrivilegeConstants.EDIT_MEDICATION_DISPENSE, PrivilegeConstants.GET_USERS, PrivilegeConstants.EDIT_USERS };
	
	@Autowired
	private PatientMergeService patientMergeService;
	
	@Autowired
	TestPatientMergeParticipant patientMergeParticipant;
	
	@Autowired
	private org.hibernate.SessionFactory sessionFactory;
	
	@BeforeEach
	void setSerializerAdminService() throws Exception {
		org.bahmni.module.dedup.api.SerializerTestSupport.configure();
	}
	
	@Test
	void mergePatients_shouldVoidNonPreferredPersonObject() throws Exception {
		executeDataSet(PATIENT_MERGE_XML);
		assertNotNull(patientMergeParticipant);
		PatientService patientService = Context.getPatientService();
		
		Patient notPreferred = patientService.getPatient(2);
		voidOrders(Collections.singleton(notPreferred));
		patientMergeService.validateMerge(patientService.getPatient(6), notPreferred);
		patientMergeService.mergePatients(patientService.getPatient(6), notPreferred);
		assertTrue(Context.getPersonService().getPerson(2).getVoided());
		
		Map<String, Integer> invocationHistory = patientMergeParticipant.invocationHistory();
		// validation runs once, in validateMerge(); mergePatients() does not repeat it
		assertEquals(1, invocationHistory.get("validateMerge"));
		assertEquals(1, invocationHistory.get("beforeCoreMerge"));
		assertEquals(1, invocationHistory.get("onCoreMerged"));
	}
	
	@Test
	void mergePatients_shouldNotMergePatientWithItself() {
		Patient patient = Context.getPatientService().getPatient(2);
		assertThrows(APIException.class, () -> patientMergeService.mergePatients(patient, patient));
	}
	
	private static final String SAME_TYPE_CHECK_ENABLED = "{\"cannotHaveSameTypeActiveOrders\":\"true\"}";
	
	private void setMergeConfig(String json) {
		Context.getAdministrationService()
		        .saveGlobalProperty(new GlobalProperty(MergeConstants.GP_PATIENT_MERGE_CONFIG, json));
	}
	
	@Test
	void validateMerge_shouldFailIfMultiplePatientsHaveActiveOrderOfSameTypeWhenConfigured() {
		setMergeConfig(SAME_TYPE_CHECK_ENABLED);
		String message = Context.getMessageSourceService().getMessage("Patient.merge.cannotHaveSameTypeActiveOrders",
		    new Object[] { "2", "7", "Drug order" }, Context.getLocale());
		Patient preferredPatient = Context.getPatientService().getPatient(2);
		Patient notPreferredPatient = Context.getPatientService().getPatient(7);
		
		assertTrue(hasActiveOrderOfType(preferredPatient, "Drug order"),
		    "Test pre-request: No Active Drug order in " + preferredPatient);
		assertTrue(hasActiveOrderOfType(notPreferredPatient, "Drug order"),
		    "Test pre-request: No Active Drug order in " + notPreferredPatient);
		APIException exception = assertThrows(APIException.class,
		    () -> patientMergeService.validateMerge(preferredPatient, notPreferredPatient));
		assertThat(exception.getMessage(), is(message));
	}
	
	@Test
	void validateMerge_shouldNotFailIfOnePatientHasActiveOrderWhenConfigured() {
		setMergeConfig(SAME_TYPE_CHECK_ENABLED);
		Patient preferredPatient = Context.getPatientService().getPatient(2);
		Patient notPreferredPatient = Context.getPatientService().getPatient(7);
		voidOrders(Collections.singleton(notPreferredPatient));
		
		assertTrue(hasActiveOrderOfType(preferredPatient, "Drug order"),
		    "Test pre-request: No Active Drug order in " + preferredPatient);
		assertFalse(hasActiveOrderOfType(notPreferredPatient, "Drug order"),
		    "Test pre-request: At least one Active Drug order in " + notPreferredPatient);
		assertDoesNotThrow(() -> patientMergeService.validateMerge(preferredPatient, notPreferredPatient));
	}
	
	@Test
	void validateMerge_shouldNotFailIfActiveOrdersAreOfDifferentTypesWhenConfigured() {
		setMergeConfig(SAME_TYPE_CHECK_ENABLED);
		Patient preferredPatient = Context.getPatientService().getPatient(2);
		Patient notPreferredPatient = Context.getPatientService().getPatient(7);
		OrderType drugOrder = Context.getOrderService().getOrderTypeByName("Drug order");
		voidOrdersForType(Collections.singleton(preferredPatient), drugOrder);
		
		assertFalse(hasActiveOrderOfType(preferredPatient, "Drug order"),
		    "Test pre-request: No Active Drug order in " + preferredPatient);
		assertTrue(hasActiveOrderOfType(preferredPatient, "Test order"),
		    "Test pre-request: At least one Active Test order in " + preferredPatient);
		assertTrue(hasActiveOrderOfType(notPreferredPatient, "Drug order"),
		    "Test pre-request: At least one Active Drug order in " + notPreferredPatient);
		assertFalse(hasActiveOrderOfType(notPreferredPatient, "Test order"),
		    "Test pre-request: No Active Test order in " + notPreferredPatient);
		assertDoesNotThrow(() -> patientMergeService.validateMerge(preferredPatient, notPreferredPatient));
	}
	
	@Test
	void validateMerge_shouldNotCheckOrderTypesWhenTheConfigKeyIsAbsent() {
		Patient preferredPatient = Context.getPatientService().getPatient(2);
		Patient notPreferredPatient = Context.getPatientService().getPatient(7);
		
		assertTrue(hasActiveOrderOfType(preferredPatient, "Drug order"));
		assertTrue(hasActiveOrderOfType(notPreferredPatient, "Drug order"));
		assertDoesNotThrow(() -> patientMergeService.validateMerge(preferredPatient, notPreferredPatient));
	}
	
	@Test
	void validateMerge_shouldNotCheckOrderTypesWhenTheConfigKeyIsNotTrue() {
		setMergeConfig("{\"cannotHaveSameTypeActiveOrders\":\"false\"}");
		Patient preferredPatient = Context.getPatientService().getPatient(2);
		Patient notPreferredPatient = Context.getPatientService().getPatient(7);
		
		assertDoesNotThrow(() -> patientMergeService.validateMerge(preferredPatient, notPreferredPatient));
	}
	
	@Test
	void mergePatients_shouldNotRepeatTheOrderValidation() {
		setMergeConfig(SAME_TYPE_CHECK_ENABLED);
		Patient preferredPatient = Context.getPatientService().getPatient(2);
		Patient notPreferredPatient = Context.getPatientService().getPatient(7);
		
		assertThrows(APIException.class, () -> patientMergeService.validateMerge(preferredPatient, notPreferredPatient));
		// the orchestrator validates before calling the EMR handler; the merge itself no longer blocks
		assertDoesNotThrow(() -> patientMergeService.mergePatients(preferredPatient, notPreferredPatient));
	}
	
	private void voidOrders(Iterable<Patient> patientsWithOrders) {
		OrderService orderService = Context.getOrderService();
		for (Patient patient : patientsWithOrders) {
			List<Order> orders = orderService.getAllOrdersByPatient(patient);
			for (Order order : orders) {
				order.setVoided(true);
			}
		}
	}
	
	private void voidOrdersForType(Collection<Patient> patients, OrderType orderType) {
		patients.forEach(patient -> Context.getOrderService().getAllOrdersByPatient(patient).forEach(order -> {
			if (order.getOrderType().equals(orderType)) {
				order.setVoided(true);
			}
		}));
	}
	
	private boolean hasActiveOrderOfType(Patient patient, String orderTypeName) {
		OrderType drugOrder = Context.getOrderService().getOrderTypeByName(orderTypeName);
		return Context.getOrderService().getAllOrdersByPatient(patient).stream().filter(Order::isActive)
		        .anyMatch(order -> Objects.equals(drugOrder, order.getOrderType()));
	}
	
	@Test
	void mergePatients_shouldMergeVisitsFromNonPreferredToPreferredPatient() throws Exception {
		executeDataSet(ENCOUNTERS_FOR_VISITS_XML);
		VisitService visitService = Context.getVisitService();
		
		Patient notPreferred = Context.getPatientService().getPatient(2);
		voidOrders(Collections.singleton(notPreferred));
		Patient preferred = Context.getPatientService().getPatient(6);
		
		// patient 2 (not preferred) has 3 unvoided visits (id = 1, 2, 3) and 1 voided visit (id = 6)
		Visit visit1 = visitService.getVisit(1);
		Visit visit2 = visitService.getVisit(2);
		Visit visit3 = visitService.getVisit(3);
		Visit visit6 = visitService.getVisit(6);
		// patient 6 (preferred) has 2 unvoided visits (id = 4, 5) and no voided visits
		Visit visit4 = visitService.getVisit(4);
		Visit visit5 = visitService.getVisit(5);
		
		List<String> encounterUuidsThatShouldBeMoved = new ArrayList<>();
		encounterUuidsThatShouldBeMoved.add(Context.getEncounterService().getEncounter(6).getUuid());
		for (Visit visit : Arrays.asList(visit1, visit2, visit3)) {
			for (Encounter encounter : visit.getEncounters()) {
				encounterUuidsThatShouldBeMoved.add(encounter.getUuid());
			}
		}
		List<Obs> originalUnvoidedObs = Context.getObsService().getObservationsByPerson(notPreferred);
		
		PersonMergeLog mergeLog = mergeAndRetrieveAudit(preferred, notPreferred);
		
		Patient merged = Context.getPatientService().getPatient(preferred.getId());
		List<Visit> mergedVisits = visitService.getVisitsByPatient(merged, true, true);
		
		assertThat(mergedVisits.size(), is(6));
		assertThat(mergedVisits, containsInAnyOrder(matchingVisit(visit1), matchingVisit(visit2), matchingVisit(visit3),
		    matchingVisit(visit4), matchingVisit(visit5), matchingVisit(visit6)));
		
		for (Visit visit : mergedVisits) {
			for (Encounter encounter : visit.getEncounters()) {
				assertThat(encounter.getPatient(), is(visit.getPatient()));
				for (Obs obs : encounter.getAllObs(true)) {
					if (!originalUnvoidedObs.contains(obs)) {
						assertThat(obs.getPerson().getId(), is(visit.getPatient().getId()));
					}
				}
			}
		}
		
		PersonMergeLogData mergeLogData = mergeLog.getPersonMergeLogData();
		assertThat(mergeLogData.getMovedVisits().size(), is(4));
		assertThat(mergeLogData.getMovedVisits(),
		    containsInAnyOrder(visit1.getUuid(), visit2.getUuid(), visit3.getUuid(), visit6.getUuid()));
		
		assertThat(mergeLogData.getMovedEncounters().size(), is(encounterUuidsThatShouldBeMoved.size()));
		assertThat(mergeLogData.getMovedEncounters(), containsInAnyOrder(encounterUuidsThatShouldBeMoved.toArray()));
	}
	
	@Test
	void mergePatients_shouldAuditMovedEncounters() throws Exception {
		Patient preferred = Context.getPatientService().getPatient(999);
		Patient notPreferred = Context.getPatientService().getPatient(7);
		voidOrders(Collections.singleton(notPreferred));
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		assertTrue(isValueInList(Context.getEncounterService().getEncounter(3).getUuid(),
		    audit.getPersonMergeLogData().getMovedEncounters()), "encounter creation not audited");
	}
	
	@Test
	void mergePatients_shouldAuditMovedIndependentObservations() throws Exception {
		Patient preferred = Context.getPatientService().getPatient(999);
		Patient notPreferred = Context.getPatientService().getPatient(7);
		voidOrders(Collections.singleton(notPreferred));
		
		Obs obs = Context.getObsService().getObs(7);
		obs.setEncounter(null);
		obs.setComment("this observation is for testing the merge");
		Context.getObsService().saveObs(obs, "Reason cannot be blank");
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		String uuid = null;
		for (Obs o : Context.getObsService().getObservationsByPerson(preferred)) {
			if (obs.getComment().equals(o.getComment())) {
				uuid = o.getUuid();
			}
		}
		assertTrue(isValueInList(uuid, audit.getPersonMergeLogData().getMovedIndependentObservations()),
		    "moving of independent observation was not audited");
	}
	
	@Test
	void mergePatients_shouldMoveAllObsWithSameHierarchy() throws Exception {
		executeDataSet(PATIENT_MERGE_OBS_WITH_GROUP_MEMBER);
		
		Patient notPreferred = Context.getPatientService().getPatient(11);
		Patient preferred = Context.getPatientService().getPatient(21);
		preferred.addName(new PersonName("Given", null, "Family"));
		Context.getPatientService().savePatient(preferred);
		
		EncounterService encounterService = Context.getEncounterService();
		
		assertEquals(57, encounterService.getEncountersByPatient(notPreferred).get(0).getId().intValue());
		assertEquals(3, encounterService.getEncounter(57).getAllObs(false).size());
		assertEquals(4, encounterService.getEncounter(57).getAllObs(true).size());
		assertEquals(1, encounterService.getEncounter(57).getObsAtTopLevel(false).size());
		assertEquals(1, encounterService.getEncounter(57).getObsAtTopLevel(true).size());
		
		patientMergeService.mergePatients(preferred, notPreferred);
		
		assertEquals(3, encounterService.getEncounter(57).getAllObs(false).size());
		assertEquals(8, encounterService.getEncounter(57).getAllObs(true).size());
		assertEquals(1, encounterService.getEncounter(57).getObsAtTopLevel(false).size());
		assertEquals(2, encounterService.getEncounter(57).getObsAtTopLevel(true).size());
	}
	
	private PersonMergeLog mergeAndRetrieveAudit(Patient preferred, Patient notPreferred) throws SerializationException {
		mergePatientsAsNonSuperUser(preferred, notPreferred);
		List<PersonMergeLog> result = Context.getPersonService().getAllPersonMergeLogs(true);
		assertTrue(result.size() > 0, "person merge was not audited");
		return result.get(0);
	}
	
	/**
	 * Runs the merge as a user who holds only {@link #MERGE_PRIVILEGES}, so a merge step that starts
	 * demanding a privilege a merging user should not need fails the tests.
	 */
	private void mergePatientsAsNonSuperUser(Patient preferred, Patient notPreferred) throws SerializationException {
		User user = Context.getUserService().getUserByUsername("butch");
		assertNotNull(user);
		Context.becomeUser(user.getSystemId());
		for (String privilege : MERGE_PRIVILEGES) {
			Context.addProxyPrivilege(privilege);
		}
		try {
			patientMergeService.mergePatients(preferred, notPreferred);
		}
		finally {
			for (String privilege : MERGE_PRIVILEGES) {
				Context.removeProxyPrivilege(privilege);
			}
			authenticate();
		}
	}
	
	@Test
	void mergePatients_shouldMoveConditionsFromNonPreferredToPreferredPatient() throws Exception {
		Patient preferred = Context.getPatientService().getPatient(999);
		Patient notPreferred = Context.getPatientService().getPatient(7);
		voidOrders(Collections.singleton(notPreferred));
		ConditionService conditionService = Context.getConditionService();
		
		saveCondition(conditionService, notPreferred, "Severe headache", null);
		assertThat(conditionService.getAllConditions(notPreferred).size(), is(1));
		assertThat(conditionService.getAllConditions(preferred).size(), is(0));
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		List<Condition> preferredConditions = conditionService.getAllConditions(preferred);
		assertThat(preferredConditions.size(), is(1));
		assertThat(preferredConditions.get(0).getCondition().getNonCoded(), is("Severe headache"));
		assertTrue(isValueInList(preferredConditions.get(0).getUuid(), audit.getPersonMergeLogData().getMovedConditions()),
		    "moving of condition was not audited");
	}
	
	@Test
	void mergePatients_shouldMoveEncounterLinkedConditionFromNonPreferredToPreferredPatient() throws Exception {
		Patient preferred = Context.getPatientService().getPatient(999);
		Patient notPreferred = Context.getPatientService().getPatient(7);
		voidOrders(Collections.singleton(notPreferred));
		ConditionService conditionService = Context.getConditionService();
		
		Encounter encounter = Context.getEncounterService().getEncounter(3);
		assertThat(encounter.getPatient(), is(notPreferred));
		saveCondition(conditionService, notPreferred, "Encounter linked condition", encounter);
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		List<Condition> preferredConditions = conditionService.getAllConditions(preferred);
		assertThat(preferredConditions.size(), is(1));
		Condition moved = preferredConditions.get(0);
		assertThat(moved.getCondition().getNonCoded(), is("Encounter linked condition"));
		assertThat(moved.getEncounter().getEncounterId(), is(3));
		assertThat(moved.getEncounter().getPatient(), is(preferred));
		assertTrue(isValueInList(moved.getUuid(), audit.getPersonMergeLogData().getMovedConditions()),
		    "moving of encounter-linked condition was not audited");
	}
	
	@Test
	void mergePatients_shouldNotMoveVoidedConditions() throws Exception {
		Patient preferred = Context.getPatientService().getPatient(999);
		Patient notPreferred = Context.getPatientService().getPatient(7);
		voidOrders(Collections.singleton(notPreferred));
		ConditionService conditionService = Context.getConditionService();
		
		saveCondition(conditionService, notPreferred, "Live condition", null);
		Condition voided = saveCondition(conditionService, notPreferred, "Voided condition", null);
		String voidedUuid = voided.getUuid();
		conditionService.voidCondition(voided, "test");
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		List<Condition> preferredConditions = conditionService.getAllConditions(preferred);
		assertThat(preferredConditions.size(), is(1));
		assertThat(preferredConditions.get(0).getCondition().getNonCoded(), is("Live condition"));
		assertFalse(isValueInList(voidedUuid, audit.getPersonMergeLogData().getMovedConditions()),
		    "voided condition should not have been moved");
	}
	
	@Test
	void mergePatients_shouldMoveAllergiesFromNonPreferredToPreferredPatient() throws Exception {
		Patient preferred = Context.getPatientService().getPatient(999);
		Patient notPreferred = Context.getPatientService().getPatient(7);
		voidOrders(Collections.singleton(notPreferred));
		PatientService patientService = Context.getPatientService();
		
		Allergy allergy = new Allergy(notPreferred, new Allergen(AllergenType.DRUG, new Concept(3), null), new Concept(4),
		        "some comment", new ArrayList<>());
		patientService.saveAllergy(allergy);
		String allergyUuid = allergy.getUuid();
		assertThat(patientService.getAllergies(notPreferred).size(), is(1));
		assertThat(patientService.getAllergies(preferred).size(), is(0));
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		Allergies preferredAllergies = patientService.getAllergies(preferred);
		assertThat(preferredAllergies.size(), is(1));
		assertThat(preferredAllergies.get(0).getUuid(), is(allergyUuid));
		assertTrue(isValueInList(allergyUuid, audit.getPersonMergeLogData().getMovedAllergies()),
		    "moving of allergy was not audited");
	}
	
	@Test
	void mergePatients_shouldNotMoveAllergyIfPreferredPatientAlreadyHasSameAllergen() throws Exception {
		Patient preferred = Context.getPatientService().getPatient(999);
		Patient notPreferred = Context.getPatientService().getPatient(7);
		voidOrders(Collections.singleton(notPreferred));
		PatientService patientService = Context.getPatientService();
		
		Concept allergen = Context.getConceptService().getConcept(3);
		Allergy preferredAllergy = new Allergy(preferred, new Allergen(AllergenType.DRUG, allergen, null), new Concept(4),
		        "preferred comment", new ArrayList<>());
		patientService.saveAllergy(preferredAllergy);
		String preferredAllergyUuid = preferredAllergy.getUuid();
		Allergy notPreferredAllergy = new Allergy(notPreferred, new Allergen(AllergenType.DRUG, allergen, null),
		        new Concept(4), "non-preferred comment", new ArrayList<>());
		patientService.saveAllergy(notPreferredAllergy);
		String notPreferredAllergyUuid = notPreferredAllergy.getUuid();
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		Allergies preferredAllergies = patientService.getAllergies(preferred);
		assertThat(preferredAllergies.size(), is(1));
		assertThat(preferredAllergies.get(0).getUuid(), is(preferredAllergyUuid));
		assertFalse(isValueInList(notPreferredAllergyUuid, audit.getPersonMergeLogData().getMovedAllergies()),
		    "duplicate allergen should not have been moved");
	}
	
	@Test
	void mergePatients_shouldMoveOnlyAllergensNotAlreadyOnPreferredPatient() throws Exception {
		Patient preferred = Context.getPatientService().getPatient(999);
		Patient notPreferred = Context.getPatientService().getPatient(7);
		voidOrders(Collections.singleton(notPreferred));
		PatientService patientService = Context.getPatientService();
		
		Concept sharedAllergen = Context.getConceptService().getConcept(3);
		patientService.saveAllergy(new Allergy(preferred, new Allergen(AllergenType.DRUG, sharedAllergen, null),
		        new Concept(4), "shared - preferred", new ArrayList<>()));
		Allergy sharedNotPreferred = new Allergy(notPreferred, new Allergen(AllergenType.DRUG, sharedAllergen, null),
		        new Concept(4), "shared - non-preferred", new ArrayList<>());
		patientService.saveAllergy(sharedNotPreferred);
		Allergy uniqueNotPreferred = new Allergy(notPreferred, new Allergen(AllergenType.DRUG, new Concept(24), null),
		        new Concept(4), "unique - non-preferred", new ArrayList<>());
		patientService.saveAllergy(uniqueNotPreferred);
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		Allergies preferredAllergies = patientService.getAllergies(preferred);
		assertThat(preferredAllergies.size(), is(2));
		List<String> movedAllergies = audit.getPersonMergeLogData().getMovedAllergies();
		assertTrue(isValueInList(uniqueNotPreferred.getUuid(), movedAllergies), "unique allergen should have been moved");
		assertFalse(isValueInList(sharedNotPreferred.getUuid(), movedAllergies),
		    "duplicate allergen should not have been moved");
	}
	
	@Test
	void mergePatients_shouldNotMoveVoidedAllergies() throws Exception {
		Patient preferred = Context.getPatientService().getPatient(999);
		Patient notPreferred = Context.getPatientService().getPatient(7);
		voidOrders(Collections.singleton(notPreferred));
		PatientService patientService = Context.getPatientService();
		
		Allergy live = new Allergy(notPreferred, new Allergen(AllergenType.DRUG, new Concept(3), null), new Concept(4),
		        "live allergy", new ArrayList<>());
		patientService.saveAllergy(live);
		String liveUuid = live.getUuid();
		Allergy voided = new Allergy(notPreferred, new Allergen(AllergenType.DRUG, new Concept(24), null), new Concept(4),
		        "voided allergy", new ArrayList<>());
		patientService.saveAllergy(voided);
		String voidedUuid = voided.getUuid();
		patientService.voidAllergy(voided, "test");
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		Allergies preferredAllergies = patientService.getAllergies(preferred);
		assertThat(preferredAllergies.size(), is(1));
		assertThat(preferredAllergies.get(0).getUuid(), is(liveUuid));
		assertFalse(isValueInList(voidedUuid, audit.getPersonMergeLogData().getMovedAllergies()),
		    "voided allergy should not have been moved");
	}
	
	@Test
	void mergePatients_shouldMoveMedicationDispensesFromNonPreferredToPreferredPatient() throws Exception {
		executeDataSet(MEDICATION_DISPENSE_XML);
		MedicationDispenseService medicationDispenseService = Context.getMedicationDispenseService();
		Patient preferred = Context.getPatientService().getPatient(999);
		Patient notPreferred = Context.getPatientService().getPatient(7);
		voidOrders(Collections.singleton(notPreferred));
		
		List<MedicationDispense> notPreferredDispenses = medicationDispenseService
		        .getMedicationDispenseByCriteria(new MedicationDispenseCriteriaBuilder().setPatient(notPreferred).build());
		assertThat(notPreferredDispenses.size(), is(2));
		List<String> movedUuids = notPreferredDispenses.stream().map(MedicationDispense::getUuid)
		        .collect(Collectors.toList());
		MedicationDispenseCriteria preferredCriteria = new MedicationDispenseCriteriaBuilder().setPatient(preferred).build();
		assertThat(medicationDispenseService.getMedicationDispenseByCriteria(preferredCriteria).size(), is(0));
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		assertThat(medicationDispenseService.getMedicationDispenseByCriteria(preferredCriteria).size(), is(2));
		assertThat(audit.getPersonMergeLogData().getMovedMedicationDispenses(), containsInAnyOrder(movedUuids.toArray()));
	}
	
	@Test
	void mergePatients_shouldNotMoveVoidedMedicationDispense() throws Exception {
		executeDataSet(MEDICATION_DISPENSE_XML);
		MedicationDispenseService medicationDispenseService = Context.getMedicationDispenseService();
		Patient preferred = Context.getPatientService().getPatient(999);
		Patient notPreferred = Context.getPatientService().getPatient(7);
		voidOrders(Collections.singleton(notPreferred));
		
		List<MedicationDispense> notPreferredDispenses = medicationDispenseService
		        .getMedicationDispenseByCriteria(new MedicationDispenseCriteriaBuilder().setPatient(notPreferred).build());
		assertThat(notPreferredDispenses.size(), is(2));
		String voidedUuid = medicationDispenseService.voidMedicationDispense(notPreferredDispenses.get(0), "test").getUuid();
		String liveUuid = notPreferredDispenses.get(1).getUuid();
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		MedicationDispenseCriteria preferredCriteria = new MedicationDispenseCriteriaBuilder().setPatient(preferred).build();
		List<MedicationDispense> preferredDispenses = medicationDispenseService
		        .getMedicationDispenseByCriteria(preferredCriteria);
		assertThat(preferredDispenses.size(), is(1));
		assertThat(preferredDispenses.get(0).getUuid(), is(liveUuid));
		assertFalse(isValueInList(voidedUuid, audit.getPersonMergeLogData().getMovedMedicationDispenses()),
		    "voided medication dispense should not have been moved");
	}
	
	@Test
	void mergePatients_shouldCopyProgramsFromNonPreferredPatient() throws Exception {
		Patient preferred = Context.getPatientService().getPatient(999);
		Patient notPreferred = Context.getPatientService().getPatient(2);
		voidOrders(Collections.singleton(notPreferred));
		
		List<PatientProgram> nonPreferredPrograms = Context.getProgramWorkflowService().getPatientPrograms(notPreferred,
		    null, null, null, null, null, false);
		List<PatientProgram> preferredPrograms = Context.getProgramWorkflowService().getPatientPrograms(preferred, null,
		    null, null, null, null, false);
		assertEquals(2, nonPreferredPrograms.size());
		assertEquals(0, preferredPrograms.size());
		List<String> programUuids = nonPreferredPrograms.stream().map(PatientProgram::getUuid).collect(Collectors.toList());
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		List<PatientProgram> updatedNonPreferredPrograms = Context.getProgramWorkflowService()
		        .getPatientPrograms(notPreferred, null, null, null, null, null, false);
		List<PatientProgram> updatedPreferredPrograms = Context.getProgramWorkflowService().getPatientPrograms(preferred,
		    null, null, null, null, null, false);
		assertEquals(0, updatedNonPreferredPrograms.size());
		assertEquals(2, updatedPreferredPrograms.size());
		assertTrue(updatedPreferredPrograms.stream().map(PatientProgram::getUuid).allMatch(programUuids::contains));
		assertTrue(audit.getPersonMergeLogData().getMovedPrograms().stream().allMatch(programUuids::contains));
	}
	
	@Test
	void mergePatients_shouldNotCopyOverRelationshipsThatAreOnlyBetweenThePreferredAndNotpreferredPatient()
	        throws Exception {
		executeDataSet(PATIENT_RELATIONSHIPS_XML);
		
		Patient preferred = Context.getPatientService().getPatient(999);
		Patient notPreferred = Context.getPatientService().getPatient(2);
		voidOrders(Collections.singleton(notPreferred));
		
		patientMergeService.mergePatients(preferred, notPreferred);
	}
	
	@Test
	void mergePatients_shouldNotCreateDuplicateRelationships() throws Exception {
		executeDataSet(PATIENT_RELATIONSHIPS_XML);
		
		Patient preferred = Context.getPatientService().getPatient(999);
		Patient notPreferred = Context.getPatientService().getPatient(2);
		voidOrders(Collections.singleton(notPreferred));
		
		patientMergeService.mergePatients(preferred, notPreferred);
		
		List<Relationship> rels = Context.getPersonService().getRelationships(preferred, new Person(1),
		    new RelationshipType(2));
		assertEquals(1, rels.size(), "duplicate relationships were not removed");
	}
	
	@Test
	void mergePatients_shouldVoidAllRelationshipsForNonPreferredPatient() throws Exception {
		executeDataSet(PATIENT_RELATIONSHIPS_XML);
		
		Patient preferred = Context.getPatientService().getPatient(999);
		Patient notPreferred = Context.getPatientService().getPatient(2);
		voidOrders(Collections.singleton(notPreferred));
		
		patientMergeService.mergePatients(preferred, notPreferred);
		
		List<Relationship> rels = Context.getPersonService().getRelationshipsByPerson(notPreferred);
		assertTrue(rels.isEmpty(), "there should not be any relationships for non preferred");
	}
	
	@Test
	void mergePatients_shouldAuditCreatedRelationships() throws Exception {
		executeDataSet(PATIENT_RELATIONSHIPS_XML);
		Patient preferred = Context.getPatientService().getPatient(7);
		Patient notPreferred = Context.getPatientService().getPatient(2);
		voidOrders(Collections.singleton(notPreferred));
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		String createdRelationshipUuid = null;
		List<Relationship> relationships = Context.getPersonService().getRelationshipsByPerson(preferred);
		for (Relationship r : relationships) {
			if (r.getPersonB().getId().equals(1) || r.getPersonA().getId().equals(1)) {
				createdRelationshipUuid = r.getUuid();
			}
		}
		assertNotNull(createdRelationshipUuid,
		    "expected relationship was not found for the preferred patient after the merge");
		assertTrue(isValueInList(createdRelationshipUuid, audit.getPersonMergeLogData().getCreatedRelationships()),
		    "relationship creation not audited");
	}
	
	@Test
	void mergePatients_shouldAuditVoidedRelationships() throws Exception {
		executeDataSet(PATIENT_RELATIONSHIPS_XML);
		Patient preferred = Context.getPatientService().getPatient(999);
		Patient notPreferred = Context.getPatientService().getPatient(2);
		voidOrders(Collections.singleton(notPreferred));
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		assertTrue(isValueInList(Context.getPersonService().getRelationship(4).getUuid(),
		    audit.getPersonMergeLogData().getVoidedRelationships()), "relationship voiding not audited");
	}
	
	@Test
	void mergePatients_shouldNotVoidRelationshipsForSameTypeAndSideWithDifferentRelatives() throws Exception {
		executeDataSet(PATIENT_RELATIONSHIPS_XML);
		
		Patient preferred = Context.getPatientService().getPatient(999);
		Patient notPreferred = Context.getPatientService().getPatient(2);
		voidOrders(Collections.singleton(notPreferred));
		
		patientMergeService.mergePatients(preferred, notPreferred);
		
		List<Relationship> rels = Context.getPersonService().getRelationships(new Person(7), preferred,
		    new RelationshipType(4));
		assertEquals(1, rels.size(), "7->999 (type 4) was removed");
		
		rels = Context.getPersonService().getRelationships(new Person(7), preferred, new RelationshipType(1));
		assertEquals(1, rels.size(), "7->999 (type 1) was removed");
	}
	
	@Test
	void mergePatients_shouldCopyNonvoidedIdentifiersToPreferredPatient() throws Exception {
		Patient preferred = Context.getPatientService().getPatient(7);
		Patient notPreferred = Context.getPatientService().getPatient(8);
		
		PatientIdentifier nonvoidedPI = null;
		PatientIdentifier voidedPI = null;
		
		for (PatientIdentifier patientIdentifier : notPreferred.getIdentifiers()) {
			if (patientIdentifier.getIdentifier().equals("7TU-8")) {
				nonvoidedPI = patientIdentifier;
			}
			if (patientIdentifier.getIdentifier().equals("ABC123")) {
				voidedPI = patientIdentifier;
			}
		}
		
		patientMergeService.mergePatients(preferred, notPreferred);
		
		assertNotNull(nonvoidedPI);
		assertTrue(containsIdentifier(new ArrayList<>(preferred.getIdentifiers()), nonvoidedPI.getIdentifier()));
		assertNotNull(voidedPI);
		assertFalse(containsIdentifier(new ArrayList<>(preferred.getIdentifiers()), voidedPI.getIdentifier()));
	}
	
	@Test
	void mergePatients_shouldCopyNonvoidedNamesToPreferredPatient() throws Exception {
		Patient preferred = Context.getPatientService().getPatient(7);
		Patient notPreferred = Context.getPatientService().getPatient(8);
		
		patientMergeService.mergePatients(preferred, notPreferred);
		
		boolean found = false;
		for (PersonName pn : preferred.getNames()) {
			if (pn.getGivenName().equals("Anet")) {
				found = true;
			}
		}
		
		assertTrue(found, "odd, user 7 didn't get user 8's names");
	}
	
	@Test
	void mergePatients_shouldAuditCreatedIdentifiers() throws Exception {
		PatientService patientService = Context.getPatientService();
		Patient preferred = patientService.getPatient(999);
		
		Patient notPreferred = patientService.getPatient(2);
		voidOrders(Collections.singleton(notPreferred));
		PatientIdentifier patientIdentifier = new PatientIdentifier();
		patientIdentifier.setIdentifier("123-0");
		patientIdentifier.setIdentifierType(patientService.getPatientIdentifierType(5));
		patientIdentifier.setLocation(new Location(1));
		notPreferred.addIdentifier(patientIdentifier);
		patientService.savePatient(notPreferred);
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		String addedIdentifierUuid = null;
		preferred = patientService.getPatient(999);
		for (PatientIdentifier id : preferred.getIdentifiers()) {
			if (id.getIdentifier().equals(patientIdentifier.getIdentifier())) {
				addedIdentifierUuid = id.getUuid();
			}
		}
		assertNotNull(addedIdentifierUuid, "expected new identifier was not found in the preferred patient after the merge");
		assertTrue(isValueInList(addedIdentifierUuid, audit.getPersonMergeLogData().getCreatedIdentifiers()),
		    "person identifier creation not audited");
	}
	
	@Test
	void mergePatients_shouldAuditCreatedNames() throws Exception {
		PatientService patientService = Context.getPatientService();
		Patient preferred = patientService.getPatient(999);
		
		Patient notPreferred = patientService.getPatient(2);
		voidOrders(Collections.singleton(notPreferred));
		PersonName name = new PersonName("first1234", "middle", "last1234");
		notPreferred.addName(name);
		patientService.savePatient(notPreferred);
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		String addedNameUuid = null;
		preferred = patientService.getPatient(999);
		for (PersonName n : preferred.getNames()) {
			if (n.getFullName().equals(name.getFullName())) {
				addedNameUuid = n.getUuid();
			}
		}
		assertNotNull(addedNameUuid, "expected new name was not found in the preferred patient after the merge");
		assertTrue(isValueInList(addedNameUuid, audit.getPersonMergeLogData().getCreatedNames()),
		    "person name creation not audited");
	}
	
	@Test
	void mergePatients_shouldMaintainSimilarButDifferentNames() throws Exception {
		executeDataSet(PATIENT_MERGE_XML);
		Patient preferredPatient = Context.getPatientService().getPatient(10000);
		Patient nonPreferredPatient = Context.getPatientService().getPatient(10001);
		
		patientMergeService.mergePatients(preferredPatient, nonPreferredPatient);
		Set<PersonName> names = preferredPatient.getNames();
		
		if ((PersonName.getFormat()).equals(OpenmrsConstants.PERSON_NAME_FORMAT_LONG)) {
			assertThat(names, containsFullName("President John Fitzgerald Kennedy Esq."));
		} else {
			assertThat(names, containsFullName("John Fitzgerald Kennedy"));
		}
	}
	
	@Test
	void mergePatients_shouldNotCopyOverDuplicatePatientIdentifiers() throws Exception {
		PatientService patientService = Context.getPatientService();
		List<Location> locations = Context.getLocationService().getAllLocations();
		assertFalse(locations.isEmpty());
		PatientIdentifierType patientIdentifierType = patientService.getPatientIdentifierType(5);
		assertNotNull(patientIdentifierType);
		
		Patient preferred = patientService.getPatient(999);
		PatientIdentifier preferredIdentifier = new PatientIdentifier();
		preferredIdentifier.setIdentifier("9999-4");
		preferredIdentifier.setIdentifierType(patientIdentifierType);
		preferredIdentifier.setLocation(locations.get(0));
		preferred.addIdentifier(preferredIdentifier);
		preferred.addName(new PersonName("givenName", "middleName", "familyName"));
		patientService.savePatient(preferred);
		
		Patient notPreferred = patientService.getPatient(7);
		voidOrders(Collections.singleton(notPreferred));
		PatientIdentifier nonPreferredIdentifier = new PatientIdentifier();
		nonPreferredIdentifier.setIdentifier("9999-4");
		nonPreferredIdentifier.setIdentifierType(patientIdentifierType);
		nonPreferredIdentifier.setLocation(locations.get(0));
		notPreferred.addIdentifier(nonPreferredIdentifier);
		patientService.savePatient(notPreferred);
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		assertEquals(notPreferred.getIdentifiers().size() - 1, audit.getPersonMergeLogData().getCreatedIdentifiers().size());
	}
	
	@Test
	void mergePatients_shouldMergePatientNames() throws Exception {
		executeDataSet(PATIENT_MERGE_XML);
		Patient preferred = Context.getPatientService().getPatient(10001);
		Patient notPreferred = Context.getPatientService().getPatient(10000);
		
		patientMergeService.mergePatients(preferred, notPreferred);
		
		assertEquals(2, preferred.getAddresses().size());
	}
	
	@Test
	void mergePatients_shouldCopyNonvoidedAddressesToPreferredPatient() throws Exception {
		Patient preferred = Context.getPatientService().getPatient(7);
		Patient notPreferred = Context.getPatientService().getPatient(8);
		
		patientMergeService.mergePatients(preferred, notPreferred);
		
		boolean found = false;
		for (PersonAddress pa : preferred.getAddresses()) {
			if (pa.getCityVillage().equals("Jabali")) {
				found = true;
			}
		}
		
		assertTrue(found, "odd, user 7 didn't get user 8's address");
	}
	
	@Test
	void mergePatients_shouldOnlyMarkAddressesOfPreferredPatientAsPreferred() throws Exception {
		PatientService patientService = Context.getPatientService();
		Patient preferred = patientService.getPatient(7);
		Patient notPreferred = patientService.getPatient(8);
		
		preferred.getPersonAddress().setPreferred(true);
		notPreferred.getPersonAddress().setPreferred(true);
		
		patientService.savePatient(preferred);
		patientService.savePatient(notPreferred);
		
		patientMergeService.mergePatients(preferred, notPreferred);
		
		assertThat(preferred.getAddresses().size(), is(2));
		
		for (PersonAddress pa : preferred.getAddresses()) {
			if (pa.getCityVillage().equals("Jabali")) {
				assertFalse(pa.getPreferred());
			}
		}
	}
	
	@Test
	void mergePatients_shouldAuditCreatedAddresses() throws Exception {
		PatientService patientService = Context.getPatientService();
		Patient preferred = patientService.getPatient(999);
		
		Patient notPreferred = patientService.getPatient(2);
		voidOrders(Collections.singleton(notPreferred));
		PersonAddress address = new PersonAddress();
		address.setAddress1("another address123");
		address.setAddress2("another address234");
		address.setCityVillage("another city");
		address.setCountry("another country");
		notPreferred.addAddress(address);
		patientService.savePatient(notPreferred);
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		String addedAddressUuid = null;
		preferred = patientService.getPatient(999);
		for (PersonAddress a : preferred.getAddresses()) {
			if (a.getAddress1().equals(address.getAddress1())) {
				addedAddressUuid = a.getUuid();
			}
		}
		assertNotNull(addedAddressUuid, "expected new address was not found in the preferred patient after the merge");
		assertTrue(isValueInList(addedAddressUuid, audit.getPersonMergeLogData().getCreatedAddresses()),
		    "person address creation not audited");
	}
	
	@Test
	void mergePatients_shouldAuditCreatedAttributes() throws Exception {
		PatientService patientService = Context.getPatientService();
		Patient preferred = patientService.getPatient(999);
		
		Patient notPreferred = patientService.getPatient(2);
		voidOrders(Collections.singleton(notPreferred));
		PersonAttribute attribute = new PersonAttribute(2);
		attribute.setValue("5089");
		attribute.setAttributeType(Context.getPersonService().getPersonAttributeType(1));
		notPreferred.addAttribute(attribute);
		patientService.savePatient(notPreferred);
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		String addedAttributeUuid = null;
		preferred = patientService.getPatient(999);
		for (PersonAttribute a : preferred.getAttributes()) {
			if (a.getValue().equals(attribute.getValue())) {
				addedAttributeUuid = a.getUuid();
			}
		}
		assertNotNull(addedAttributeUuid, "expected new attribute was not found in the preferred patient after the merge");
		assertTrue(isValueInList(addedAttributeUuid, audit.getPersonMergeLogData().getCreatedAttributes()),
		    "person attribute creation not audited");
	}
	
	@Test
	void mergePatients_shouldKeepThePreferredPatientsAttributeWhenItsTypeIsOnTheIgnoreList() throws Exception {
		PatientService patientService = Context.getPatientService();
		PersonAttributeType type = Context.getPersonService().getPersonAttributeType(1);
		Patient preferred = patientService.getPatient(999);
		Patient notPreferred = patientService.getPatient(2);
		voidOrders(Collections.singleton(notPreferred));
		preferred.addAttribute(attributeOfType(type, "verified-value"));
		patientService.savePatient(preferred);
		notPreferred.addAttribute(attributeOfType(type, "unverified-value"));
		patientService.savePatient(notPreferred);
		
		patientMergeService.mergePatients(preferred, notPreferred, Collections.singletonList(type.getName()));
		
		Patient merged = patientService.getPatient(999);
		assertEquals("verified-value", merged.getAttribute(type).getValue());
		for (PersonAttribute attribute : merged.getAttributes()) {
			if (attribute.getAttributeType().equals(type)) {
				assertEquals("verified-value", attribute.getValue(), "the unverified value must not be copied");
				assertFalse(attribute.getVoided(), "the verified attribute must not be voided");
			}
		}
	}
	
	@Test
	void mergePatients_shouldStillReplaceTheAttributeWhenItsTypeIsNotOnTheIgnoreList() throws Exception {
		PatientService patientService = Context.getPatientService();
		PersonAttributeType type = Context.getPersonService().getPersonAttributeType(1);
		Patient preferred = patientService.getPatient(999);
		Patient notPreferred = patientService.getPatient(2);
		voidOrders(Collections.singleton(notPreferred));
		preferred.addAttribute(attributeOfType(type, "verified-value"));
		patientService.savePatient(preferred);
		notPreferred.addAttribute(attributeOfType(type, "unverified-value"));
		patientService.savePatient(notPreferred);
		
		patientMergeService.mergePatients(preferred, notPreferred, Collections.singletonList("some other type"));
		
		assertEquals("unverified-value", patientService.getPatient(999).getAttribute(type).getValue());
	}
	
	private PersonAttribute attributeOfType(PersonAttributeType type, String value) {
		PersonAttribute attribute = new PersonAttribute();
		attribute.setAttributeType(type);
		attribute.setValue(value);
		return attribute;
	}
	
	@Test
	void mergePatients_shouldMaintainSimilarButDifferentAddresses() throws Exception {
		executeDataSet(PATIENT_MERGE_XML);
		Patient preferredPatient = Context.getPatientService().getPatient(10000);
		Patient nonPreferredPatient = Context.getPatientService().getPatient(10001);
		
		patientMergeService.mergePatients(preferredPatient, nonPreferredPatient);
		Set<PersonAddress> addresses = preferredPatient.getAddresses();
		
		assertThat(addresses, containsAddress(
		    "a1:Apartment ABC, a2:123 fake st, cv:Faketown, sp:null, c:null, cd:null, nc:null, pc:1234, lat:null, long:null"));
		assertThat(addresses, containsAddress(
		    "a1:Apartment ABC, a2:123 fake st, cv:Faketown, sp:Fakeland, c:null, cd:null, nc:null, pc:null, lat:null, long:null"));
	}
	
	@Test
	void mergePatients_shouldAuditPriorCauseOfDeath() throws Exception {
		PatientService patientService = Context.getPatientService();
		Patient preferred = patientService.getPatient(999);
		preferred.setCauseOfDeath(Context.getConceptService().getConcept(3));
		preferred.setDeathDate(new Date());
		preferred.setDead(true);
		preferred.addName(new PersonName("givenName", "middleName", "familyName"));
		patientService.savePatient(preferred);
		
		Patient notPreferred = patientService.getPatient(7);
		voidOrders(Collections.singleton(notPreferred));
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		assertEquals(Context.getConceptService().getConcept(3).getUuid(),
		    audit.getPersonMergeLogData().getPriorCauseOfDeath(), "prior cause of death was not audited");
	}
	
	@Test
	void mergePatients_shouldAuditPriorDateOfBirth() throws Exception {
		PatientService patientService = Context.getPatientService();
		GregorianCalendar cDate = new GregorianCalendar();
		cDate.setTime(new Date());
		cDate.set(Calendar.MILLISECOND, 0);
		cDate.set(Calendar.YEAR, 2000);
		Patient preferred = patientService.getPatient(999);
		preferred.setBirthdate(cDate.getTime());
		preferred.addName(new PersonName("givenName", "middleName", "familyName"));
		patientService.savePatient(preferred);
		
		Patient notPreferred = patientService.getPatient(7);
		voidOrders(Collections.singleton(notPreferred));
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		assertEquals(cDate.getTime(), audit.getPersonMergeLogData().getPriorDateOfBirth(),
		    "prior date of birth was not audited");
	}
	
	@Test
	void mergePatients_shouldAuditPriorDateOfBirthEstimated() throws Exception {
		PatientService patientService = Context.getPatientService();
		GregorianCalendar cDate = new GregorianCalendar();
		cDate.setTime(new Date());
		cDate.set(Calendar.YEAR, 2000);
		Patient preferred = patientService.getPatient(999);
		preferred.setBirthdate(cDate.getTime());
		preferred.setBirthdateEstimated(true);
		preferred.addName(new PersonName("givenName", "middleName", "familyName"));
		patientService.savePatient(preferred);
		
		Patient notPreferred = patientService.getPatient(7);
		voidOrders(Collections.singleton(notPreferred));
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		assertTrue(audit.getPersonMergeLogData().isPriorDateOfBirthEstimated(),
		    "prior estimated date of birth was not audited");
	}
	
	@Test
	void mergePatients_shouldAuditPriorDateOfDeath() throws Exception {
		PatientService patientService = Context.getPatientService();
		GregorianCalendar cDate = new GregorianCalendar();
		cDate.setTime(new Date());
		cDate.set(Calendar.MILLISECOND, 0);
		Patient preferred = patientService.getPatient(999);
		preferred.setDeathDate(cDate.getTime());
		preferred.setDead(true);
		preferred.setCauseOfDeath(Context.getConceptService().getConcept(3));
		preferred.addName(new PersonName("givenName", "middleName", "familyName"));
		patientService.savePatient(preferred);
		
		Patient notPreferred = patientService.getPatient(7);
		voidOrders(Collections.singleton(notPreferred));
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		assertEquals(cDate.getTime(), audit.getPersonMergeLogData().getPriorDateOfDeath(),
		    "prior date of death was not audited");
	}
	
	@Test
	void mergePatients_shouldAuditPriorGender() throws Exception {
		PatientService patientService = Context.getPatientService();
		Patient preferred = patientService.getPatient(999);
		preferred.setGender("M");
		preferred.addName(new PersonName("givenName", "middleName", "familyName"));
		patientService.savePatient(preferred);
		
		Patient notPreferred = patientService.getPatient(7);
		voidOrders(Collections.singleton(notPreferred));
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		assertEquals("M", audit.getPersonMergeLogData().getPriorGender(), "prior gender was not audited");
	}
	
	@Test
	void mergePatients_shouldChangeUserRecordsOfNonPreferredPersonToPreferredPerson() throws Exception {
		executeDataSet(USERS_WHO_ARE_PATIENTS_XML);
		PatientService patientService = Context.getPatientService();
		Patient notPreferred = patientService.getPatient(2);
		voidOrders(Collections.singleton(notPreferred));
		
		patientMergeService.mergePatients(patientService.getPatient(6), notPreferred);
		
		User user = Context.getUserService().getUser(2);
		assertEquals(6, user.getPerson().getId().intValue());
	}
	
	@Test
	void mergePatients_shouldAuditMovedUsers() throws Exception {
		PatientService patientService = Context.getPatientService();
		Patient preferred = patientService.getPatient(999);
		Patient notPreferred = patientService.getPatient(7);
		voidOrders(Collections.singleton(notPreferred));
		
		User user = Context.getUserService().getUser(501);
		user.setPerson(notPreferred);
		Context.getUserService().saveUser(user);
		
		PersonMergeLog audit = mergeAndRetrieveAudit(preferred, notPreferred);
		
		assertTrue(
		    isValueInList(Context.getUserService().getUser(501).getUuid(), audit.getPersonMergeLogData().getMovedUsers()),
		    "user association change not audited");
	}
	
	private boolean containsIdentifier(List<PatientIdentifier> identifiers, String identifier) {
		for (PatientIdentifier patientIdentifier : identifiers) {
			if (patientIdentifier.getIdentifier().equals(identifier)) {
				return true;
			}
		}
		return false;
	}
	
	private Condition saveCondition(ConditionService conditionService, Patient patient, String nonCoded,
	        Encounter encounter) {
		CodedOrFreeText codedOrFreeText = new CodedOrFreeText();
		codedOrFreeText.setNonCoded(nonCoded);
		Condition condition = new Condition();
		condition.setCondition(codedOrFreeText);
		condition.setClinicalStatus(ConditionClinicalStatus.ACTIVE);
		condition.setPatient(patient);
		condition.setEncounter(encounter);
		return conditionService.saveCondition(condition);
	}
	
	private boolean isValueInList(String value, List<String> list) {
		return list != null && list.contains(value);
	}
	
	private Matcher<Visit> matchingVisit(Visit expected) {
		return new BaseMatcher<Visit>() {
			
			@Override
			public boolean matches(Object argument) {
				Visit visit = (Visit) argument;
				return OpenmrsUtil.nullSafeEquals(visit.getLocation(), expected.getLocation())
				        && OpenmrsUtil.nullSafeEquals(visit.getVisitType(), expected.getVisitType())
				        && OpenmrsUtil.nullSafeEquals(visit.getIndication(), expected.getIndication())
				        && OpenmrsUtil.nullSafeEquals(visit.getStartDatetime(), expected.getStartDatetime())
				        && OpenmrsUtil.nullSafeEquals(visit.getStopDatetime(), expected.getStopDatetime())
				        && visit.getEncounters().size() == expected.getEncounters().size();
			}
			
			@Override
			public void describeTo(Description description) {
				description.appendText("a visit matching ").appendValue(expected);
			}
		};
	}
	
	@Test
	void mergePatients_shouldSaveWhatTheParticipantRecordedInEveryHook() throws Exception {
		executeDataSet(PATIENT_MERGE_XML);
		PatientService patientService = Context.getPatientService();
		Patient preferred = patientService.getPatient(6);
		Patient notPreferred = patientService.getPatient(2);
		voidOrders(Collections.singleton(notPreferred));
		
		patientMergeService.mergePatients(preferred, notPreferred);
		
		List<org.bahmni.module.dedup.api.model.ParticipantMergeLogData> logs = org.bahmni.module.dedup.api.SerializerTestSupport
		        .savedParticipantData(sessionFactory);
		assertEquals(1, logs.size());
		Map<String, List<String>> expected = new LinkedHashMap<>();
		expected.put("before", Arrays.asList("b1", "b2"));
		expected.put("core", Collections.singletonList("c1"));
		assertEquals(expected, logs.get(0).getParticipantData().get("TestPatientMergeParticipant"));
	}
}
