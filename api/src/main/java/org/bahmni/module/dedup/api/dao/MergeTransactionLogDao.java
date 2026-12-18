/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.dao;

import org.bahmni.module.dedup.api.model.MergeStepStatus;
import org.bahmni.module.dedup.api.model.MergeTransactionLog;
import org.bahmni.module.dedup.api.model.MergeTransactionDetailLog;

public interface MergeTransactionLogDao {
	
	MergeTransactionLog create(String requester, String retainedPatientUuid, String mergedPatientUuid);
	
	MergeTransactionDetailLog recordHandlerResult(String transactionUuid, String system, MergeStepStatus status,
	        String info);
	
	void markCompleted(String transactionUuid);
	
	void markFailed(String transactionUuid);
	
	MergeTransactionLog getByUuid(String transactionUuid);
	
	MergeTransactionLog findActiveMergeByPatientUuid(String patientUuid);
}
