/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.fhir2.providers;

import ca.uhn.fhir.rest.server.exceptions.UnprocessableEntityException;
import ca.uhn.fhir.rest.server.exceptions.ForbiddenOperationException;
import ca.uhn.fhir.rest.server.exceptions.InvalidRequestException;
import ca.uhn.fhir.rest.server.exceptions.ResourceVersionConflictException;
import org.bahmni.module.dedup.api.model.MergeTransactionLog;
import org.bahmni.module.dedup.api.service.BahmniPatientMergeOrchestrator;
import org.bahmni.module.dedup.fhir2.mappers.PatientMergeMapper;
import org.hl7.fhir.r4.model.StringType;
import org.hl7.fhir.r4.model.Parameters;
import org.hl7.fhir.r4.model.Patient;
import org.hl7.fhir.r4.model.Reference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.openmrs.module.fhir2.api.FhirPatientService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PatientMergeResourceProviderTest {
	
	private static final String SOURCE = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";
	
	private static final String TARGET = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
	
	private static final String TRANSACTION = "cccccccc-cccc-cccc-cccc-cccccccccccc";
	
	@Mock
	private BahmniPatientMergeOrchestrator orchestrator;
	
	@Mock
	private FhirPatientService fhirPatientService;
	
	private PatientMergeResourceProvider provider;
	
	@BeforeEach
	void setUp() {
		provider = new PatientMergeResourceProvider(orchestrator, fhirPatientService, new PatientMergeMapper());
	}
	
	@Test
	void getResourceType_shouldBePatient() {
		assertSame(Patient.class, provider.getResourceType());
	}
	
	@Test
	void merge_shouldMergeTargetIntoSourceAndReturnTheRetainedPatient() {
		MergeTransactionLog transaction = new MergeTransactionLog();
		transaction.setUuid(TRANSACTION);
		when(orchestrator.merge(TARGET, SOURCE)).thenReturn(transaction);
		Patient retained = new Patient();
		when(fhirPatientService.get(TARGET)).thenReturn(retained);
		
		Parameters response = provider.merge(new Reference("Patient/" + SOURCE), new Reference("Patient/" + TARGET));
		
		Parameters result = (Parameters) response.getParameterFirstRep().getResource();
		Parameters input = (Parameters) result.getParameter().get(0).getResource();
		assertEquals(TRANSACTION, ((StringType) input.getParameterFirstRep().getValue()).getValue());
		assertSame(retained, result.getParameter().get(2).getResource());
	}
	
	@Test
	void merge_shouldLetAHandlerFailureBecomeAnOrdinaryError() {
		when(orchestrator.merge(TARGET, SOURCE))
		        .thenThrow(new UnprocessableEntityException("Merge " + TRANSACTION + " failed in 'emr'"));
		
		assertThrows(UnprocessableEntityException.class,
		    () -> provider.merge(new Reference("Patient/" + SOURCE), new Reference("Patient/" + TARGET)));
		verify(fhirPatientService, never()).get(anyString());
	}
	
	@Test
	void merge_shouldLetValidationProblemsBecomeOrdinaryFhirErrors() {
		when(orchestrator.merge(TARGET, SOURCE)).thenThrow(new ForbiddenOperationException("no privilege"));
		
		assertThrows(ForbiddenOperationException.class,
		    () -> provider.merge(new Reference("Patient/" + SOURCE), new Reference("Patient/" + TARGET)));
	}
	
	@Test
	void merge_shouldLetAnActiveMergeConflictBecomeAnOrdinaryFhirError() {
		when(orchestrator.merge(TARGET, SOURCE)).thenThrow(new ResourceVersionConflictException("already merging"));
		
		assertThrows(ResourceVersionConflictException.class,
		    () -> provider.merge(new Reference("Patient/" + SOURCE), new Reference("Patient/" + TARGET)));
	}
	
	@Test
	void merge_shouldAcceptABareUuidReference() {
		MergeTransactionLog transaction = new MergeTransactionLog();
		transaction.setUuid(TRANSACTION);
		when(orchestrator.merge(TARGET, SOURCE)).thenReturn(transaction);
		when(fhirPatientService.get(TARGET)).thenReturn(new Patient());
		
		provider.merge(new Reference(SOURCE), new Reference(TARGET));
		
		verify(orchestrator).merge(TARGET, SOURCE);
	}
	
	@Test
	void merge_shouldRejectAnInvalidReferenceBeforeCallingTheOrchestrator() {
		assertThrows(InvalidRequestException.class, () -> provider.merge(null, new Reference("Patient/" + TARGET)));
		verifyNoInteractions(orchestrator);
	}
}
