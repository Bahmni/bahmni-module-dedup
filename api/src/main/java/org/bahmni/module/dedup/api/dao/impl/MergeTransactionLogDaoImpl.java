/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.dao.impl;

import org.bahmni.module.dedup.api.constants.MergeConstants;
import org.bahmni.module.dedup.api.dao.MergeTransactionLogDao;
import org.bahmni.module.dedup.api.model.MergeStepStatus;
import org.bahmni.module.dedup.api.model.MergeTransactionLog;
import org.bahmni.module.dedup.api.model.MergeTransactionDetailLog;
import org.bahmni.module.dedup.api.model.MergeTransactionStatus;
import org.hibernate.SessionFactory;
import org.openmrs.api.APIException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

@Component("bahmniMergeTransactionDao")
public class MergeTransactionLogDaoImpl implements MergeTransactionLogDao {
	
	private final SessionFactory sessionFactory;
	
	@Autowired
	public MergeTransactionLogDaoImpl(@Qualifier("sessionFactory") SessionFactory sessionFactory) {
		this.sessionFactory = sessionFactory;
	}
	
	@Override
	@Transactional
	public MergeTransactionLog create(String requester, String retainedPatientUuid, String mergedPatientUuid) {
		MergeTransactionLog transaction = new MergeTransactionLog();
		transaction.setRequester(requester);
		transaction.setRetainedPatientUuid(retainedPatientUuid);
		transaction.setMergedPatientUuid(mergedPatientUuid);
		transaction.setDateStarted(new Date());
		transaction.setStatus(MergeTransactionStatus.STARTED);
		sessionFactory.getCurrentSession().save(transaction);
		return transaction;
	}
	
	@Override
	@Transactional
	public MergeTransactionDetailLog recordHandlerResult(String transactionUuid, String system, MergeStepStatus status,
	        String info) {
		MergeTransactionDetailLog entry = new MergeTransactionDetailLog();
		entry.setMergeTransactionLog(requireByUuid(transactionUuid));
		entry.setSystem(system);
		entry.setStatus(status);
		entry.setInfo(info);
		sessionFactory.getCurrentSession().save(entry);
		return entry;
	}
	
	@Override
	@Transactional
	public void markCompleted(String transactionUuid) {
		close(transactionUuid, MergeTransactionStatus.COMPLETED);
	}
	
	@Override
	@Transactional
	public void markFailed(String transactionUuid) {
		close(transactionUuid, MergeTransactionStatus.FAILED);
	}
	
	@Override
	@Transactional(readOnly = true)
	public MergeTransactionLog getByUuid(String transactionUuid) {
		return sessionFactory.getCurrentSession()
		        .createQuery("from MergeTransactionLog t where t.uuid = :uuid", MergeTransactionLog.class)
		        .setParameter("uuid", transactionUuid).uniqueResult();
	}
	
	@Override
	@Transactional(readOnly = true)
	public MergeTransactionLog findActiveMergeByPatientUuid(String patientUuid) {
		List<MergeTransactionLog> found = sessionFactory.getCurrentSession()
		        .createQuery("from MergeTransactionLog t where t.status = :status "
		                + "and (t.retainedPatientUuid = :patientUuid or t.mergedPatientUuid = :patientUuid) order by t.id",
		            MergeTransactionLog.class)
		        .setParameter("status", MergeTransactionStatus.STARTED).setParameter("patientUuid", patientUuid)
		        .setMaxResults(1).list();
		return found.isEmpty() ? null : found.get(0);
	}
	
	private void close(String transactionUuid, MergeTransactionStatus status) {
		MergeTransactionLog transaction = requireByUuid(transactionUuid);
		transaction.setStatus(status);
		transaction.setDateCompleted(new Date());
		sessionFactory.getCurrentSession().saveOrUpdate(transaction);
	}
	
	private MergeTransactionLog requireByUuid(String transactionUuid) {
		MergeTransactionLog transaction = getByUuid(transactionUuid);
		if (transaction == null) {
			throw new APIException(String.format(MergeConstants.ERR_TRANSACTION_NOT_FOUND, transactionUuid));
		}
		return transaction;
	}
}
