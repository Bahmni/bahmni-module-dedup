/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.fhir2.mappers;

import ca.uhn.fhir.rest.server.exceptions.InvalidRequestException;
import org.hl7.fhir.r4.model.OperationOutcome;
import org.hl7.fhir.r4.model.Parameters;
import org.hl7.fhir.r4.model.Patient;
import org.hl7.fhir.r4.model.Reference;
import org.hl7.fhir.r4.model.StringType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PatientMergeMapperTest {
	
	private static final String SOURCE = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";
	
	private static final String TARGET = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
	
	private static final String TRANSACTION = "cccccccc-cccc-cccc-cccc-cccccccccccc";
	
	@Test
	void toResponse_shouldReturnTheInputAnInformationOutcomeAndTheRetainedPatient() {
		Patient retained = new Patient();
		
		Parameters response = new PatientMergeMapper().toResponse(TRANSACTION, SOURCE, TARGET, retained);
		
		assertEquals("return", response.getParameterFirstRep().getName());
		Parameters result = (Parameters) response.getParameterFirstRep().getResource();
		Parameters input = (Parameters) param(result, "input").getResource();
		assertEquals(TRANSACTION, ((StringType) param(input, "merge-transaction-id").getValue()).getValue());
		assertEquals("Patient/" + SOURCE, ((Reference) param(input, "source-patient").getValue()).getReference());
		assertEquals("Patient/" + TARGET, ((Reference) param(input, "target-patient").getValue()).getReference());
		OperationOutcome outcome = (OperationOutcome) param(result, "outcome").getResource();
		assertEquals(OperationOutcome.IssueSeverity.INFORMATION, outcome.getIssueFirstRep().getSeverity());
		assertEquals(OperationOutcome.IssueType.INFORMATIONAL, outcome.getIssueFirstRep().getCode());
		assertEquals("Successfully merged Patient/" + SOURCE + " into Patient/" + TARGET + ".",
		    outcome.getIssueFirstRep().getDiagnostics());
		assertSame(retained, param(result, "patient").getResource());
	}
	
	@Test
	void toPatientUuid_shouldAcceptAPatientReferenceAndABareUuid() {
		PatientMergeMapper mapper = new PatientMergeMapper();
		
		assertEquals(SOURCE, mapper.toPatientUuid(new Reference("Patient/" + SOURCE), "source-patient"));
		assertEquals(SOURCE, mapper.toPatientUuid(new Reference(SOURCE), "source-patient"));
	}
	
	@Test
	void toPatientUuid_shouldRejectMissingBlankOtherTypeAndIdlessReferences() {
		PatientMergeMapper mapper = new PatientMergeMapper();
		
		assertThrows(InvalidRequestException.class, () -> mapper.toPatientUuid(null, "source-patient"));
		assertThrows(InvalidRequestException.class, () -> mapper.toPatientUuid(new Reference(" "), "source-patient"));
		assertThrows(InvalidRequestException.class,
		    () -> mapper.toPatientUuid(new Reference("Practitioner/" + SOURCE), "source-patient"));
		assertThrows(InvalidRequestException.class, () -> mapper.toPatientUuid(new Reference("Patient/"), "source-patient"));
	}
	
	private static Parameters.ParametersParameterComponent param(Parameters parameters, String name) {
		return parameters.getParameter().stream().filter(p -> name.equals(p.getName())).findFirst().orElse(null);
	}
}
