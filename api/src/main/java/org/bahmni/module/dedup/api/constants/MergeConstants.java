/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.constants;

public final class MergeConstants {
	
	private MergeConstants() {
	}
	
	public static final String MERGE_PATIENTS_PRIVILEGE = "Merge Patients";
	
	public static final String SYSTEM_EMR = "emr";
	
	public static final String SYSTEM_VALIDATION = "validation";
	
	public static final String GP_PATIENT_MERGE_CONFIG = "patientMerge.config";
	
	public static final String CONFIG_IGNORE_ATTRIBUTES = "ignoreAttributes";
	
	public static final String CONFIG_CANNOT_HAVE_SAME_TYPE_ACTIVE_ORDERS = "cannotHaveSameTypeActiveOrders";
	
	public static final String ERR_MERGE_CONFIG_INVALID = "The global property '%s' must be a JSON object of strings";
	
	public static final String INFO_EMR_MERGE_COMPLETED = "emr merge completed";
	
	public static final String OPERATION_MERGE = "$merge";
	
	public static final String RESOURCE_TYPE_PATIENT = "Patient";
	
	public static final String PATIENT_REFERENCE_PREFIX = RESOURCE_TYPE_PATIENT + "/";
	
	public static final String PARAM_SOURCE_PATIENT = "source-patient";
	
	public static final String PARAM_TARGET_PATIENT = "target-patient";
	
	public static final String PARAM_MERGE_TRANSACTION_ID = "merge-transaction-id";
	
	public static final String PARAM_RETURN = "return";
	
	public static final String PARAM_INPUT = "input";
	
	public static final String PARAM_OUTCOME = "outcome";
	
	public static final String PARAM_PATIENT = "patient";
	
	public static final String MSG_MERGE_SUCCEEDED = "Successfully merged Patient/%s into Patient/%s.";
	
	public static final String ERR_INSUFFICIENT_PRIVILEGE = "Insufficient privilege";
	
	public static final String LOG_PRIVILEGE_DENIED = "Merge denied: user '%s' lacks the '%s' privilege";
	
	public static final String LOG_HANDLER_STARTED = "Merge %s: calling the '%s' handler";
	
	public static final String LOG_HANDLER_SUCCEEDED = "Merge %s: the '%s' handler succeeded: %s";
	
	public static final String ERR_PATIENT_PARAMETER_REQUIRED = "The %s is required";
	
	public static final String ERR_SAME_PATIENT = "The source and target patient must be different";
	
	public static final String ERR_PATIENT_NOT_FOUND = "Patient not found: %s";
	
	public static final String ERR_PATIENT_VOIDED = "Patient %s is voided and cannot take part in a merge";
	
	public static final String ERR_PATIENT_IN_ACTIVE_MERGE = "Patient %s is already part of an active merge (merge-transaction-id %s)";
	
	public static final String ERR_MERGE_FAILED = "Merge %s failed in '%s': %s";
	
	public static final String ERR_COMPENSATION_UNSUPPORTED = "Compensation is not supported by the '%s' merge handler";
	
	public static final String ERR_EMR_MERGE_NOT_RECORDED = "Could not record the EMR merge: %s";
	
	public static final String ERR_TRANSACTION_NOT_FOUND = "Merge transaction not found: %s";
	
	public static final String ERR_PARTICIPANT_DATA_NOT_SERIALIZED = "Could not serialize the participant merge data: %s";
}
