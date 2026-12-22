/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.dao.impl;

import org.bahmni.module.dedup.api.dao.ParticipantMergeLogDao;
import org.bahmni.module.dedup.api.model.ParticipantMergeLog;
import org.hibernate.SessionFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component("bahmniParticipantMergeLogDao")
public class ParticipantMergeLogDaoImpl implements ParticipantMergeLogDao {
	
	private final SessionFactory sessionFactory;
	
	@Autowired
	public ParticipantMergeLogDaoImpl(@Qualifier("sessionFactory") SessionFactory sessionFactory) {
		this.sessionFactory = sessionFactory;
	}
	
	@Override
	@Transactional
	public ParticipantMergeLog save(ParticipantMergeLog log) {
		sessionFactory.getCurrentSession().saveOrUpdate(log);
		return log;
	}
}
