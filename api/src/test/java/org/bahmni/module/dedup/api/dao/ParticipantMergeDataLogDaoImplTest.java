/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.dao;

import org.bahmni.module.dedup.api.SerializerTestSupport;
import org.bahmni.module.dedup.api.model.ParticipantMergeDataLog;
import org.bahmni.module.dedup.api.model.ParticipantMergeLogData;
import org.bahmni.module.dedup.api.service.ParticipantMergeDataLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Person;
import org.openmrs.api.context.Context;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ParticipantMergeDataLogDaoImplTest extends BaseModuleContextSensitiveTest {
	
	@Autowired
	private ParticipantMergeDataLogService service;
	
	@Autowired
	private org.hibernate.SessionFactory sessionFactory;
	
	@BeforeEach
	void setSerializerAdminService() throws Exception {
		org.bahmni.module.dedup.api.SerializerTestSupport.configure();
	}
	
	@Test
	void save_shouldSerializeTheDataAndReadItBack() throws Exception {
		Person winner = Context.getPersonService().getPerson(1);
		Person loser = Context.getPersonService().getPerson(2);
		Map<String, List<String>> data = new LinkedHashMap<>();
		data.put("table_b", new java.util.ArrayList<>(Arrays.asList("2", "1")));
		ParticipantMergeLogData logData = new ParticipantMergeLogData();
		logData.addParticipantData("Participant 1", data);
		ParticipantMergeDataLog log = new ParticipantMergeDataLog();
		log.setWinner(winner);
		log.setLoser(loser);
		log.setParticipantMergeLogData(logData);
		
		service.save(log);
		
		assertNotNull(log.getSerializedMergedData());
		assertNotNull(log.getCreator());
		Context.flushSession();
		List<ParticipantMergeLogData> found = SerializerTestSupport.savedParticipantData(sessionFactory);
		assertEquals(1, found.size());
		assertEquals(data, found.get(0).getParticipantData().get("Participant 1"));
	}
}
