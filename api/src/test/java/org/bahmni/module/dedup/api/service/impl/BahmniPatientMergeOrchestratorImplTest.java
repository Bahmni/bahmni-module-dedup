/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.service.impl;

import ca.uhn.fhir.rest.server.exceptions.UnprocessableEntityException;
import org.bahmni.module.dedup.api.constants.MergeConstants;
import ca.uhn.fhir.rest.server.exceptions.ForbiddenOperationException;
import ca.uhn.fhir.rest.server.exceptions.InvalidRequestException;
import ca.uhn.fhir.rest.server.exceptions.ResourceNotFoundException;
import ca.uhn.fhir.rest.server.exceptions.ResourceVersionConflictException;
import org.bahmni.module.dedup.api.context.ModuleContext;
import org.bahmni.module.dedup.api.dao.MergeTransactionLogDao;
import org.bahmni.module.dedup.api.model.MergeStepStatus;
import org.bahmni.module.dedup.api.model.MergeTransactionLog;
import org.bahmni.module.dedup.api.service.BahmniPatientMergeOrchestrator;
import org.bahmni.module.dedup.api.spi.MergeHandlerContext;
import org.bahmni.module.dedup.api.spi.PatientMergeHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.openmrs.Patient;
import org.openmrs.User;
import org.openmrs.api.PatientService;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BahmniPatientMergeOrchestratorImplTest {
	
	private static final String RETAINED_UUID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
	
	private static final String MERGED_UUID = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";
	
	private static final String TRANSACTION_UUID = "cccccccc-cccc-cccc-cccc-cccccccccccc";
	
	@Mock
	private PatientService patientService;
	
	@Mock
	private MergeTransactionLogDao dao;
	
	@Mock
	private ModuleContext moduleContext;
	
	private Patient retained;
	
	private Patient merged;
	
	private MergeTransactionLog transaction;
	
	private final List<String> callOrder = new ArrayList<>();
	
	@BeforeEach
	void setUp() {
		retained = patient(1, RETAINED_UUID);
		merged = patient(2, MERGED_UUID);
		when(patientService.getPatientByUuid(RETAINED_UUID)).thenReturn(retained);
		when(patientService.getPatientByUuid(MERGED_UUID)).thenReturn(merged);
		when(moduleContext.hasPrivilege(MergeConstants.MERGE_PATIENTS_PRIVILEGE)).thenReturn(true);
		User user = new User();
		user.setUsername("registrar");
		when(moduleContext.getAuthenticatedUser()).thenReturn(user);
		
		transaction = new MergeTransactionLog();
		transaction.setUuid(TRANSACTION_UUID);
		when(dao.create(anyString(), anyString(), anyString())).thenReturn(transaction);
		when(dao.getByUuid(TRANSACTION_UUID)).thenReturn(transaction);
	}
	
	@Test
	void merge_shouldRunHandlersInOrderAndLogEachOne() {
		RecordingHandler last = new RecordingHandler("emr", 100, null);
		RecordingHandler first = new RecordingHandler("online-appointment", 0, null);
		BahmniPatientMergeOrchestrator orchestrator = orchestrator(last, first);
		
		MergeTransactionLog result = orchestrator.merge(RETAINED_UUID, MERGED_UUID);
		
		assertSame(transaction, result);
		assertEquals(Arrays.asList("online-appointment", "emr"), callOrder);
		InOrder inOrder = inOrder(dao);
		inOrder.verify(dao).create("registrar", RETAINED_UUID, MERGED_UUID);
		inOrder.verify(dao).recordHandlerResult(TRANSACTION_UUID, "online-appointment", MergeStepStatus.SUCCESS,
		    "online-appointment ok");
		inOrder.verify(dao).recordHandlerResult(TRANSACTION_UUID, "emr", MergeStepStatus.SUCCESS, "emr ok");
		inOrder.verify(dao).markCompleted(TRANSACTION_UUID);
		verify(dao, never()).markFailed(anyString());
	}
	
	@Test
	void merge_shouldGiveEveryHandlerTheTransactionIdPatientsAndRequester() {
		RecordingHandler handler = new RecordingHandler("emr", 0, null);
		
		orchestrator(handler).merge(RETAINED_UUID, MERGED_UUID);
		
		MergeHandlerContext context = handler.context;
		assertEquals(TRANSACTION_UUID, context.getMergeTransactionId());
		assertEquals("registrar", context.getRequester());
		assertSame(retained, context.getPreferred());
		assertSame(merged, context.getNotPreferred());
	}
	
	@Test
	void merge_shouldStopAtTheFailedHandlerLogItAsFailedAndMarkTheTransactionFailed() {
		RuntimeException failure = new IllegalStateException("conflicting appointment");
		RecordingHandler ok = new RecordingHandler("online-appointment", 0, null);
		RecordingHandler failing = new RecordingHandler("emr", 50, failure);
		RecordingHandler never = new RecordingHandler("pacs", 100, null);
		
		UnprocessableEntityException thrown = assertThrows(UnprocessableEntityException.class,
		    () -> orchestrator(never, failing, ok).merge(RETAINED_UUID, MERGED_UUID));
		
		assertTrue(thrown.getMessage().contains(TRANSACTION_UUID));
		assertTrue(thrown.getMessage().contains("'emr'"));
		assertSame(failure, thrown.getCause());
		assertEquals(Arrays.asList("online-appointment", "emr"), callOrder);
		InOrder inOrder = inOrder(dao);
		inOrder.verify(dao).recordHandlerResult(TRANSACTION_UUID, "online-appointment", MergeStepStatus.SUCCESS,
		    "online-appointment ok");
		inOrder.verify(dao).recordHandlerResult(TRANSACTION_UUID, "emr", MergeStepStatus.FAILED, "conflicting appointment");
		inOrder.verify(dao).markFailed(TRANSACTION_UUID);
		verify(dao, times(2)).recordHandlerResult(anyString(), anyString(), any(MergeStepStatus.class), any());
		verify(dao, never()).markCompleted(anyString());
	}
	
	@Test
	void merge_shouldLogTheExceptionClassWhenTheFailureHasNoMessage() {
		RecordingHandler failing = new RecordingHandler("emr", 0, new IllegalStateException());
		
		assertThrows(UnprocessableEntityException.class, () -> orchestrator(failing).merge(RETAINED_UUID, MERGED_UUID));
		
		verify(dao).recordHandlerResult(TRANSACTION_UUID, "emr", MergeStepStatus.FAILED,
		    IllegalStateException.class.getName());
	}
	
	@Test
	void merge_shouldRejectAUserWithoutThePrivilegeAndCreateNothing() {
		when(moduleContext.hasPrivilege(MergeConstants.MERGE_PATIENTS_PRIVILEGE)).thenReturn(false);
		RecordingHandler handler = new RecordingHandler("emr", 0, null);
		
		assertThrows(ForbiddenOperationException.class, () -> orchestrator(handler).merge(RETAINED_UUID, MERGED_UUID));
		
		verifyNoInteractions(dao);
		assertTrue(callOrder.isEmpty());
	}
	
	@Test
	void merge_shouldRejectAnUnknownRetainedPatientAndCreateNothing() {
		when(patientService.getPatientByUuid(RETAINED_UUID)).thenReturn(null);
		
		assertThrows(ResourceNotFoundException.class,
		    () -> orchestrator(new RecordingHandler("emr", 0, null)).merge(RETAINED_UUID, MERGED_UUID));
		
		verify(dao, never()).create(anyString(), anyString(), anyString());
	}
	
	@Test
	void merge_shouldRejectAnUnknownMergedPatientAndCreateNothing() {
		when(patientService.getPatientByUuid(MERGED_UUID)).thenReturn(null);
		
		assertThrows(ResourceNotFoundException.class,
		    () -> orchestrator(new RecordingHandler("emr", 0, null)).merge(RETAINED_UUID, MERGED_UUID));
		
		verify(dao, never()).create(anyString(), anyString(), anyString());
	}
	
	@Test
	void merge_shouldRejectAVoidedPatientAndCreateNothing() {
		merged.setVoided(true);
		
		assertThrows(InvalidRequestException.class,
		    () -> orchestrator(new RecordingHandler("emr", 0, null)).merge(RETAINED_UUID, MERGED_UUID));
		
		verify(dao, never()).create(anyString(), anyString(), anyString());
	}
	
	@Test
	void merge_shouldRejectBlankUuids() {
		BahmniPatientMergeOrchestrator orchestrator = orchestrator(new RecordingHandler("emr", 0, null));
		
		assertThrows(InvalidRequestException.class, () -> orchestrator.merge(" ", MERGED_UUID));
		assertThrows(InvalidRequestException.class, () -> orchestrator.merge(RETAINED_UUID, null));
		verify(dao, never()).create(anyString(), anyString(), anyString());
	}
	
	@Test
	void merge_shouldRejectMergingAPatientIntoItself() {
		when(patientService.getPatientByUuid(MERGED_UUID)).thenReturn(retained);
		
		assertThrows(InvalidRequestException.class,
		    () -> orchestrator(new RecordingHandler("emr", 0, null)).merge(RETAINED_UUID, MERGED_UUID));
		
		verify(dao, never()).create(anyString(), anyString(), anyString());
	}
	
	@Test
	void merge_shouldRejectWhenTheRetainedPatientIsInAnotherActiveMerge() {
		MergeTransactionLog active = new MergeTransactionLog();
		active.setUuid("dddddddd-dddd-dddd-dddd-dddddddddddd");
		when(dao.findActiveMergeByPatientUuid(RETAINED_UUID)).thenReturn(active);
		
		ResourceVersionConflictException thrown = assertThrows(ResourceVersionConflictException.class,
		    () -> orchestrator(new RecordingHandler("emr", 0, null)).merge(RETAINED_UUID, MERGED_UUID));
		
		assertTrue(thrown.getMessage().contains(RETAINED_UUID));
		assertTrue(thrown.getMessage().contains(active.getUuid()));
		verify(dao, never()).create(anyString(), anyString(), anyString());
	}
	
	@Test
	void merge_shouldRejectWhenTheMergedPatientIsInAnotherActiveMerge() {
		MergeTransactionLog active = new MergeTransactionLog();
		active.setUuid("dddddddd-dddd-dddd-dddd-dddddddddddd");
		when(dao.findActiveMergeByPatientUuid(MERGED_UUID)).thenReturn(active);
		
		ResourceVersionConflictException thrown = assertThrows(ResourceVersionConflictException.class,
		    () -> orchestrator(new RecordingHandler("emr", 0, null)).merge(RETAINED_UUID, MERGED_UUID));
		
		assertTrue(thrown.getMessage().contains(MERGED_UUID));
		assertTrue(thrown.getMessage().contains(active.getUuid()));
		verify(dao, never()).create(anyString(), anyString(), anyString());
	}
	
	@Test
	void merge_shouldRecordTheSystemIdWhenTheUserHasNoUsername() {
		User user = new User();
		user.setSystemId("3-4");
		when(moduleContext.getAuthenticatedUser()).thenReturn(user);
		
		orchestrator(new RecordingHandler("emr", 0, null)).merge(RETAINED_UUID, MERGED_UUID);
		
		verify(dao).create("3-4", RETAINED_UUID, MERGED_UUID);
	}
	
	@Test
	void merge_shouldRecordUnknownWhenNoUserIsAuthenticated() {
		when(moduleContext.getAuthenticatedUser()).thenReturn(null);
		
		orchestrator(new RecordingHandler("emr", 0, null)).merge(RETAINED_UUID, MERGED_UUID);
		
		verify(dao).create("unknown", RETAINED_UUID, MERGED_UUID);
	}
	
	@Test
	void merge_shouldCompleteWhenThereAreNoHandlers() {
		orchestrator().merge(RETAINED_UUID, MERGED_UUID);
		
		verify(dao).markCompleted(TRANSACTION_UUID);
		verify(dao, never()).recordHandlerResult(anyString(), anyString(), any(), any());
	}
	
	@Test
	void compensate_shouldNotBeSupportedByDefault() {
		PatientMergeHandler handler = new RecordingHandler("emr", 0, null);
		
		UnsupportedOperationException thrown = assertThrows(UnsupportedOperationException.class,
		    () -> handler.compensate(null));
		
		assertTrue(thrown.getMessage().contains("emr"));
	}
	
	private BahmniPatientMergeOrchestrator orchestrator(PatientMergeHandler... handlers) {
		return new BahmniPatientMergeOrchestratorImpl(patientService, dao, moduleContext, Arrays.asList(handlers));
	}
	
	private static Patient patient(int id, String uuid) {
		Patient patient = new Patient(id);
		patient.setUuid(uuid);
		return patient;
	}
	
	private class RecordingHandler implements PatientMergeHandler {
		
		private final String system;
		
		private final int order;
		
		private final RuntimeException failure;
		
		private MergeHandlerContext context;
		
		RecordingHandler(String system, int order, RuntimeException failure) {
			this.system = system;
			this.order = order;
			this.failure = failure;
		}
		
		@Override
		public String getSystem() {
			return system;
		}
		
		@Override
		public String merge(MergeHandlerContext context) {
			callOrder.add(system);
			this.context = context;
			if (failure != null) {
				throw failure;
			}
			return system + " ok";
		}
		
		@Override
		public int getOrder() {
			return order;
		}
	}
}
