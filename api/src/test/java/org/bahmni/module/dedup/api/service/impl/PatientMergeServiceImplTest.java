/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.service.impl;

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
import org.openmrs.Patient;
import org.openmrs.PatientProgram;
import org.openmrs.PersonName;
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
import org.openmrs.util.OpenmrsUtil;
import org.openmrs.util.PrivilegeConstants;
import org.springframework.beans.factory.annotation.Autowired;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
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
	
	@BeforeEach
	void setSerializerAdminService() throws Exception {
		SimpleXStreamSerializer serializer = (SimpleXStreamSerializer) Context.getSerializationService()
		        .getDefaultSerializer();
		Field adminService = SimpleXStreamSerializer.class.getDeclaredField("adminService");
		adminService.setAccessible(true);
		adminService.set(serializer, Context.getAdministrationService());
	}
	
	@Test
	void mergePatients_shouldVoidNonPreferredPersonObject() throws Exception {
		executeDataSet(PATIENT_MERGE_XML);
		PatientService patientService = Context.getPatientService();
		
		Patient notPreferred = patientService.getPatient(2);
		voidOrders(Collections.singleton(notPreferred));
		patientMergeService.mergePatients(patientService.getPatient(6), notPreferred);
		assertTrue(Context.getPersonService().getPerson(2).getVoided());
	}
	
	@Test
	void mergePatients_shouldNotMergePatientWithItself() {
		Patient patient = Context.getPatientService().getPatient(2);
		assertThrows(APIException.class, () -> patientMergeService.mergePatients(patient, patient));
	}
	
	@Test
	void mergePatients_shouldFailIfMultiplePatientsHaveActiveOrderOfSameType() {
		String message = Context.getMessageSourceService().getMessage("Patient.merge.cannotHaveSameTypeActiveOrders",
		    new Object[] { "2", "7", "Drug order" }, Context.getLocale());
		Patient preferredPatient = Context.getPatientService().getPatient(2);
		Patient notPreferredPatient = Context.getPatientService().getPatient(7);
		
		assertTrue(hasActiveOrderOfType(preferredPatient, "Drug order"),
		    "Test pre-request: No Active Drug order in " + preferredPatient);
		assertTrue(hasActiveOrderOfType(notPreferredPatient, "Drug order"),
		    "Test pre-request: No Active Drug order in " + notPreferredPatient);
		APIException exception = assertThrows(APIException.class,
		    () -> patientMergeService.mergePatients(preferredPatient, notPreferredPatient));
		assertThat(exception.getMessage(), is(message));
	}
	
	@Test
	void mergePatients_shouldNotFailIfOnePatientHasActiveOrder() {
		Patient preferredPatient = Context.getPatientService().getPatient(2);
		Patient notPreferredPatient = Context.getPatientService().getPatient(7);
		voidOrders(Collections.singleton(notPreferredPatient));
		
		assertTrue(hasActiveOrderOfType(preferredPatient, "Drug order"),
		    "Test pre-request: No Active Drug order in " + preferredPatient);
		assertFalse(hasActiveOrderOfType(notPreferredPatient, "Drug order"),
		    "Test pre-request: At least one Active Drug order in " + notPreferredPatient);
		assertDoesNotThrow(() -> patientMergeService.mergePatients(preferredPatient, notPreferredPatient));
	}
	
	@Test
	void mergePatients_shouldNotFailIfMultiplePatientsHaveActiveOrderOfDifferentTypes() {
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
}
