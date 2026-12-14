/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.dao;

import org.bahmni.module.dedup.api.constants.MergeConstants;
import org.bahmni.module.dedup.api.model.MergeStepStatus;
import org.bahmni.module.dedup.api.model.MergeTransactionLog;
import org.bahmni.module.dedup.api.model.MergeTransactionDetailLog;
import org.bahmni.module.dedup.api.model.MergeTransactionStatus;
import org.junit.jupiter.api.Test;
import org.openmrs.api.APIException;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MergeTransactionLogDaoImplTest extends BaseModuleContextSensitiveTest {
	
	private static final String RETAINED = "11111111-1111-1111-1111-111111111111";
	
	private static final String MERGED = "22222222-2222-2222-2222-222222222222";
	
	private static final String OTHER = "33333333-3333-3333-3333-333333333333";
	
	@Autowired
	private MergeTransactionLogDao dao;
	
	@Autowired
	private org.hibernate.SessionFactory sessionFactory;
	
	private List<MergeTransactionDetailLog> logsOf(String transactionUuid) {
		return sessionFactory.getCurrentSession()
		        .createQuery("from MergeTransactionDetailLog l where l.mergeTransactionLog.uuid = :uuid order by l.id",
		            MergeTransactionDetailLog.class)
		        .setParameter("uuid", transactionUuid).list();
	}
	
	@Test
	void create_shouldSaveAStartedTransactionWithAUuid() {
		MergeTransactionLog created = dao.create("admin", RETAINED, MERGED);
		
		MergeTransactionLog found = dao.getByUuid(created.getUuid());
		assertNotNull(found);
		assertEquals(MergeTransactionStatus.STARTED, found.getStatus());
		assertEquals("admin", found.getRequester());
		assertEquals(RETAINED, found.getRetainedPatientUuid());
		assertEquals(MERGED, found.getMergedPatientUuid());
		assertNotNull(found.getDateStarted());
		assertNull(found.getDateCompleted());
	}
	
	@Test
	void getByUuid_shouldReturnNullForUnknownUuid() {
		assertNull(dao.getByUuid("does-not-exist"));
	}
	
	@Test
	void recordHandlerResult_shouldKeepRowsInTheOrderTheyWereWritten() {
		MergeTransactionLog transaction = dao.create("admin", RETAINED, MERGED);
		
		dao.recordHandlerResult(transaction.getUuid(), "online-appointment", MergeStepStatus.SUCCESS, "done");
		dao.recordHandlerResult(transaction.getUuid(), "emr", MergeStepStatus.FAILED, "conflict");
		dao.recordHandlerResult(transaction.getUuid(), "pacs", MergeStepStatus.SKIPPED, null);
		
		List<MergeTransactionDetailLog> logs = logsOf(transaction.getUuid());
		assertEquals(3, logs.size());
		assertEquals("online-appointment", logs.get(0).getSystem());
		assertEquals(MergeStepStatus.SUCCESS, logs.get(0).getStatus());
		assertEquals("done", logs.get(0).getInfo());
		assertEquals("emr", logs.get(1).getSystem());
		assertEquals(MergeStepStatus.FAILED, logs.get(1).getStatus());
		assertEquals("pacs", logs.get(2).getSystem());
		assertEquals(MergeStepStatus.SKIPPED, logs.get(2).getStatus());
		assertNull(logs.get(2).getInfo());
	}
	
	@Test
	void recordHandlerResult_shouldCutAnInfoTextThatIsTooLong() {
		MergeTransactionLog transaction = dao.create("admin", RETAINED, MERGED);
		String tooLong = new String(new char[MergeConstants.MAX_LOG_INFO_LENGTH + 500]).replace('\0', 'x');
		
		dao.recordHandlerResult(transaction.getUuid(), "emr", MergeStepStatus.FAILED, tooLong);
		
		assertEquals(MergeConstants.MAX_LOG_INFO_LENGTH, logsOf(transaction.getUuid()).get(0).getInfo().length());
	}
	
	@Test
	void recordHandlerResult_shouldFailForUnknownTransaction() {
		assertThrows(APIException.class,
		    () -> dao.recordHandlerResult("does-not-exist", "emr", MergeStepStatus.SUCCESS, "x"));
	}
	
	@Test
	void recordHandlerResult_shouldKeepRowsPerTransaction() {
		MergeTransactionLog first = dao.create("admin", RETAINED, MERGED);
		MergeTransactionLog second = dao.create("admin", OTHER, "44444444-4444-4444-4444-444444444444");
		dao.recordHandlerResult(first.getUuid(), "emr", MergeStepStatus.SUCCESS, "a");
		dao.recordHandlerResult(second.getUuid(), "emr", MergeStepStatus.SUCCESS, "b");
		
		assertEquals(1, logsOf(first.getUuid()).size());
		assertEquals("a", logsOf(first.getUuid()).get(0).getInfo());
	}
	
	@Test
	void markCompleted_shouldSetStatusAndCompletionDate() {
		MergeTransactionLog transaction = dao.create("admin", RETAINED, MERGED);
		
		dao.markCompleted(transaction.getUuid());
		
		MergeTransactionLog found = dao.getByUuid(transaction.getUuid());
		assertEquals(MergeTransactionStatus.COMPLETED, found.getStatus());
		assertNotNull(found.getDateCompleted());
	}
	
	@Test
	void markFailed_shouldSetStatusAndCompletionDate() {
		MergeTransactionLog transaction = dao.create("admin", RETAINED, MERGED);
		
		dao.markFailed(transaction.getUuid());
		
		MergeTransactionLog found = dao.getByUuid(transaction.getUuid());
		assertEquals(MergeTransactionStatus.FAILED, found.getStatus());
		assertNotNull(found.getDateCompleted());
	}
	
	@Test
	void markCompleted_shouldFailForUnknownTransaction() {
		assertThrows(APIException.class, () -> dao.markCompleted("does-not-exist"));
	}
	
	@Test
	void findActiveMergeByPatientUuid_shouldFindThePatientInEitherRole() {
		MergeTransactionLog transaction = dao.create("admin", RETAINED, MERGED);
		
		assertEquals(transaction.getUuid(), dao.findActiveMergeByPatientUuid(RETAINED).getUuid());
		assertEquals(transaction.getUuid(), dao.findActiveMergeByPatientUuid(MERGED).getUuid());
	}
	
	@Test
	void findActiveMergeByPatientUuid_shouldReturnNullForAPatientInNoMerge() {
		dao.create("admin", RETAINED, MERGED);
		
		assertNull(dao.findActiveMergeByPatientUuid(OTHER));
	}
	
	@Test
	void findActiveMergeByPatientUuid_shouldIgnoreFinishedTransactions() {
		MergeTransactionLog completed = dao.create("admin", RETAINED, MERGED);
		dao.markCompleted(completed.getUuid());
		MergeTransactionLog failed = dao.create("admin", OTHER, "44444444-4444-4444-4444-444444444444");
		dao.markFailed(failed.getUuid());
		
		assertNull(dao.findActiveMergeByPatientUuid(RETAINED));
		assertNull(dao.findActiveMergeByPatientUuid(MERGED));
		assertNull(dao.findActiveMergeByPatientUuid(OTHER));
	}
}
