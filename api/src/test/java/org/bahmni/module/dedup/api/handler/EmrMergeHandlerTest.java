/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.handler;

import org.bahmni.module.dedup.api.constants.MergeConstants;
import org.bahmni.module.dedup.api.context.ModuleContext;
import org.bahmni.module.dedup.api.service.PatientMergeService;
import org.bahmni.module.dedup.api.service.impl.TestPatientMergeParticipant;
import org.bahmni.module.dedup.api.spi.MergeHandlerContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Order;
import org.openmrs.Patient;
import org.openmrs.User;
import org.openmrs.api.APIException;
import org.openmrs.api.context.Context;
import org.openmrs.serialization.SerializationException;
import org.openmrs.serialization.SimpleXStreamSerializer;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmrMergeHandlerTest extends BaseModuleContextSensitiveTest {
	
	private static final String PATIENT_MERGE_XML = "org/openmrs/api/include/PatientServiceTest-mergePatients.xml";
	
	@Autowired
	private EmrMergeHandler handler;
	
	@Autowired
	private TestPatientMergeParticipant participant;
	
	@BeforeEach
	void setSerializerAdminService() throws Exception {
		SimpleXStreamSerializer serializer = (SimpleXStreamSerializer) Context.getSerializationService()
		        .getDefaultSerializer();
		Field adminService = SimpleXStreamSerializer.class.getDeclaredField("adminService");
		adminService.setAccessible(true);
		adminService.set(serializer, Context.getAdministrationService());
	}
	
	@Test
	void shouldBeTheEmrSystemAndRunLast() {
		assertEquals("emr", handler.getSystem());
		assertEquals(Ordered.LOWEST_PRECEDENCE, handler.getOrder());
	}
	
	@Test
	void merge_shouldMergeThePatientsAndStillFireTheParticipantHooks() throws Exception {
		executeDataSet(PATIENT_MERGE_XML);
		Patient preferred = Context.getPatientService().getPatient(6);
		Patient notPreferred = Context.getPatientService().getPatient(2);
		for (Order order : Context.getOrderService().getAllOrdersByPatient(notPreferred)) {
			order.setVoided(true);
		}
		
		String info = handler.merge(new MergeHandlerContext(preferred, notPreferred, null, new User()));
		
		assertEquals("emr merge completed", info);
		assertTrue(Context.getPersonService().getPerson(2).getVoided());
		Map<String, Integer> history = participant.invocationHistory();
		assertNull(history.get("validateMerge"));
		assertEquals(1, history.get("beforeCoreMerge"));
		assertEquals(1, history.get("onCoreMerged"));
	}
	
	@Test
	void merge_shouldPassTheMergeServiceFailureOn() {
		Patient patient = Context.getPatientService().getPatient(2);
		
		assertThrows(APIException.class, () -> handler.merge(new MergeHandlerContext(patient, patient, null, new User())));
	}
	
	@Test
	void merge_shouldWrapASerializationFailureInAnApiException() throws Exception {
		PatientMergeService service = mock(PatientMergeService.class);
		Patient preferred = new Patient(1);
		Patient notPreferred = new Patient(2);
		doThrow(new SerializationException("cannot serialize")).when(service).mergePatients(any(Patient.class),
		    any(Patient.class), anyList());
		
		APIException thrown = assertThrows(APIException.class, () -> new EmrMergeHandler(service, moduleContextWith(null))
		        .merge(new MergeHandlerContext(preferred, notPreferred, "tx-1", new User())));
		
		assertTrue(thrown.getMessage().contains("cannot serialize"));
		assertSame(SerializationException.class, thrown.getCause().getClass());
	}
	
	@Test
	void merge_shouldKeepTheConfiguredAttributesOfTheRetainedPatient() throws Exception {
		PatientMergeService service = mock(PatientMergeService.class);
		Patient preferred = new Patient(1);
		Patient notPreferred = new Patient(2);
		
		new EmrMergeHandler(service, moduleContextWith(" phoneNumber, email ,,"))
		        .merge(new MergeHandlerContext(preferred, notPreferred, "tx-1", new User()));
		
		verify(service).mergePatients(preferred, notPreferred, Arrays.asList("phoneNumber", "email"));
	}
	
	@Test
	void merge_shouldIgnoreNoAttributeWhenNothingIsConfigured() throws Exception {
		PatientMergeService service = mock(PatientMergeService.class);
		Patient preferred = new Patient(1);
		Patient notPreferred = new Patient(2);
		
		new EmrMergeHandler(service, moduleContextWith(null))
		        .merge(new MergeHandlerContext(preferred, notPreferred, "tx-1", new User()));
		
		verify(service).mergePatients(preferred, notPreferred, Collections.emptyList());
	}
	
	private static ModuleContext moduleContextWith(String ignoreAttributes) {
		ModuleContext moduleContext = mock(ModuleContext.class);
		Map<String, String> config = ignoreAttributes == null ? Collections.emptyMap()
		        : Collections.singletonMap(MergeConstants.CONFIG_IGNORE_ATTRIBUTES, ignoreAttributes);
		when(moduleContext.getPatientMergeConfig()).thenReturn(config);
		return moduleContext;
	}
}
