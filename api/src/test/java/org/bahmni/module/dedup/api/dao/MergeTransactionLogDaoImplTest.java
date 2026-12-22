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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Patient;
import org.openmrs.User;
import org.openmrs.api.APIException;
import org.openmrs.api.context.Context;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MergeTransactionLogDaoImplTest extends BaseModuleContextSensitiveTest {
	
	@Autowired
	private MergeTransactionLogDao dao;
	
	private User requester;
	
	private Patient retained;
	
	private Patient merged;
	
	private Patient other;
	
	private Patient another;
	
	@BeforeEach
	void setUp() {
		requester = Context.getAuthenticatedUser();
		retained = Context.getPatientService().getPatient(2);
		merged = Context.getPatientService().getPatient(6);
		other = Context.getPatientService().getPatient(7);
		another = Context.getPatientService().getPatient(8);
	}
	
	@Autowired
	private org.hibernate.SessionFactory sessionFactory;
	
	private List<MergeTransactionDetailLog> logsOf(String transactionUuid) {
		return sessionFactory.getCurrentSession()
		        .createQuery("from MergeTransactionDetailLog l where l.mergeTransactionLog.uuid = :uuid order by l.id",
		            MergeTransactionDetailLog.class)
		        .setParameter("uuid", transactionUuid).list();
	}
	
	@Test
	void create_shouldSaveAPendingTransactionWithAUuid() {
		MergeTransactionLog created = dao.create(requester, retained, merged);
		
		MergeTransactionLog found = dao.getByUuid(created.getUuid());
		assertNotNull(found);
		assertEquals(MergeTransactionStatus.PENDING, found.getStatus());
		assertEquals(requester, found.getRequester());
		assertEquals(retained, found.getRetainedPatient());
		assertEquals(merged, found.getMergedPatient());
		assertNotNull(found.getDateStarted());
		assertNull(found.getDateCompleted());
	}
	
	@Test
	void getByUuid_shouldReturnNullForUnknownUuid() {
		assertNull(dao.getByUuid("does-not-exist"));
	}
	
	@Test
	void recordHandlerResult_shouldKeepRowsInTheOrderTheyWereWritten() {
		MergeTransactionLog transaction = dao.create(requester, retained, merged);
		
		dao.recordHandlerResult(transaction.getUuid(), "online-appointment", MergeStepStatus.SUCCESS, "done");
		dao.recordHandlerResult(transaction.getUuid(), "emr", MergeStepStatus.FAILED, "conflict");
		dao.recordHandlerResult(transaction.getUuid(), "pacs", MergeStepStatus.SUCCESS, null);
		
		List<MergeTransactionDetailLog> logs = logsOf(transaction.getUuid());
		assertEquals(3, logs.size());
		assertEquals("online-appointment", logs.get(0).getSystem());
		assertEquals(MergeStepStatus.SUCCESS, logs.get(0).getStatus());
		assertEquals("done", logs.get(0).getInfo());
		assertEquals("emr", logs.get(1).getSystem());
		assertEquals(MergeStepStatus.FAILED, logs.get(1).getStatus());
		assertEquals("pacs", logs.get(2).getSystem());
		assertEquals(MergeStepStatus.SUCCESS, logs.get(2).getStatus());
		assertNull(logs.get(2).getInfo());
	}
	
	@Test
	void recordHandlerResult_shouldStoreALongInfoWithoutCuttingIt() {
		MergeTransactionLog transaction = dao.create(requester, retained, merged);
		String longInfo = String.join("", Collections.nCopies(500, "conflict-detail; "));
		
		dao.recordHandlerResult(transaction.getUuid(), "emr", MergeStepStatus.FAILED, longInfo);
		sessionFactory.getCurrentSession().flush();
		sessionFactory.getCurrentSession().clear();
		
		assertEquals(longInfo, logsOf(transaction.getUuid()).get(0).getInfo());
	}
	
	@Test
	void recordHandlerResult_shouldFailForUnknownTransaction() {
		assertThrows(APIException.class,
		    () -> dao.recordHandlerResult("does-not-exist", "emr", MergeStepStatus.SUCCESS, "x"));
	}
	
	@Test
	void recordHandlerResult_shouldKeepRowsPerTransaction() {
		MergeTransactionLog first = dao.create(requester, retained, merged);
		MergeTransactionLog second = dao.create(requester, other, another);
		dao.recordHandlerResult(first.getUuid(), "emr", MergeStepStatus.SUCCESS, "a");
		dao.recordHandlerResult(second.getUuid(), "emr", MergeStepStatus.SUCCESS, "b");
		
		assertEquals(1, logsOf(first.getUuid()).size());
		assertEquals("a", logsOf(first.getUuid()).get(0).getInfo());
	}
	
	@Test
	void markInProgress_shouldMovePendingToInProgressWithoutCompletionDate() {
		MergeTransactionLog transaction = dao.create(requester, retained, merged);
		
		dao.markInProgress(transaction.getUuid());
		
		MergeTransactionLog found = dao.getByUuid(transaction.getUuid());
		assertEquals(MergeTransactionStatus.IN_PROGRESS, found.getStatus());
		assertNull(found.getDateCompleted());
	}
	
	@Test
	void markInProgress_shouldNotReopenAFinishedTransaction() {
		MergeTransactionLog completed = dao.create(requester, retained, merged);
		dao.markCompleted(completed.getUuid());
		MergeTransactionLog failed = dao.create(requester, other, another);
		dao.markFailed(failed.getUuid());
		
		dao.markInProgress(completed.getUuid());
		dao.markInProgress(failed.getUuid());
		
		assertEquals(MergeTransactionStatus.COMPLETED, dao.getByUuid(completed.getUuid()).getStatus());
		assertEquals(MergeTransactionStatus.FAILED, dao.getByUuid(failed.getUuid()).getStatus());
	}
	
	@Test
	void markInProgress_shouldFailForUnknownTransaction() {
		assertThrows(APIException.class, () -> dao.markInProgress("does-not-exist"));
	}
	
	@Test
	void markCompleted_shouldSetStatusAndCompletionDate() {
		MergeTransactionLog transaction = dao.create(requester, retained, merged);
		
		dao.markCompleted(transaction.getUuid());
		
		MergeTransactionLog found = dao.getByUuid(transaction.getUuid());
		assertEquals(MergeTransactionStatus.COMPLETED, found.getStatus());
		assertNotNull(found.getDateCompleted());
	}
	
	@Test
	void markFailed_shouldSetStatusAndCompletionDate() {
		MergeTransactionLog transaction = dao.create(requester, retained, merged);
		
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
	void findActiveMergeByPatient_shouldFindThePatientInEitherRole() {
		MergeTransactionLog transaction = dao.create(requester, retained, merged);
		
		assertEquals(transaction.getUuid(), dao.findActiveMergeByPatient(retained).getUuid());
		assertEquals(transaction.getUuid(), dao.findActiveMergeByPatient(merged).getUuid());
	}
	
	@Test
	void findActiveMergeByPatient_shouldFindAnInProgressTransaction() {
		MergeTransactionLog transaction = dao.create(requester, retained, merged);
		dao.markInProgress(transaction.getUuid());
		
		assertEquals(transaction.getUuid(), dao.findActiveMergeByPatient(retained).getUuid());
		assertEquals(transaction.getUuid(), dao.findActiveMergeByPatient(merged).getUuid());
	}
	
	@Test
	void findActiveMergeByPatient_shouldReturnNullForAPatientInNoMerge() {
		dao.create(requester, retained, merged);
		
		assertNull(dao.findActiveMergeByPatient(other));
	}
	
	@Test
	void findActiveMergeByPatient_shouldIgnoreFinishedTransactions() {
		MergeTransactionLog completed = dao.create(requester, retained, merged);
		dao.markCompleted(completed.getUuid());
		MergeTransactionLog failed = dao.create(requester, other, another);
		dao.markFailed(failed.getUuid());
		
		assertNull(dao.findActiveMergeByPatient(retained));
		assertNull(dao.findActiveMergeByPatient(merged));
		assertNull(dao.findActiveMergeByPatient(other));
	}
}
