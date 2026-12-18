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
import org.apache.commons.lang3.StringUtils;
import org.bahmni.module.dedup.api.constants.MergeConstants;
import org.hl7.fhir.r4.model.OperationOutcome;
import org.hl7.fhir.r4.model.Parameters;
import org.hl7.fhir.r4.model.Patient;
import org.hl7.fhir.r4.model.Reference;
import org.hl7.fhir.r4.model.StringType;
import org.springframework.stereotype.Component;

@Component("bahmniPatientMergeMapper")
public class PatientMergeMapper {
	
	public String toPatientUuid(Reference reference, String parameterName) {
		if (reference == null || StringUtils.isBlank(reference.getReference())) {
			throw new InvalidRequestException(String.format(MergeConstants.ERR_REFERENCE_REQUIRED, parameterName));
		}
		String resourceType = reference.getReferenceElement().getResourceType();
		String uuid = reference.getReferenceElement().getIdPart();
		if (StringUtils.isBlank(uuid)
		        || (resourceType != null && !MergeConstants.RESOURCE_TYPE_PATIENT.equals(resourceType))) {
			throw new InvalidRequestException(
			        String.format(MergeConstants.ERR_REFERENCE_INVALID, parameterName, reference.getReference()));
		}
		return uuid;
	}
	
	public Parameters toResponse(String mergeTransactionId, String sourceUuid, String targetUuid, Patient mergedPatient) {
		OperationOutcome outcome = new OperationOutcome();
		outcome.addIssue().setSeverity(OperationOutcome.IssueSeverity.INFORMATION)
		        .setCode(OperationOutcome.IssueType.INFORMATIONAL)
		        .setDiagnostics(String.format(MergeConstants.MSG_MERGE_SUCCEEDED, sourceUuid, targetUuid));
		
		Parameters input = new Parameters();
		input.addParameter().setName(MergeConstants.PARAM_MERGE_TRANSACTION_ID).setValue(new StringType(mergeTransactionId));
		input.addParameter().setName(MergeConstants.PARAM_SOURCE_PATIENT)
		        .setValue(new Reference(MergeConstants.PATIENT_REFERENCE_PREFIX + sourceUuid));
		input.addParameter().setName(MergeConstants.PARAM_TARGET_PATIENT)
		        .setValue(new Reference(MergeConstants.PATIENT_REFERENCE_PREFIX + targetUuid));
		
		Parameters result = new Parameters();
		result.addParameter().setName(MergeConstants.PARAM_INPUT).setResource(input);
		result.addParameter().setName(MergeConstants.PARAM_OUTCOME).setResource(outcome);
		result.addParameter().setName(MergeConstants.PARAM_PATIENT).setResource(mergedPatient);
		
		Parameters response = new Parameters();
		response.addParameter().setName(MergeConstants.PARAM_RETURN).setResource(result);
		return response;
	}
}
