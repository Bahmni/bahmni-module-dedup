/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.service.impl;

import org.bahmni.module.dedup.api.constants.MergeConstants;
import org.bahmni.module.dedup.api.dao.ParticipantMergeDataLogDao;
import org.bahmni.module.dedup.api.model.ParticipantMergeDataLog;
import org.bahmni.module.dedup.api.service.ParticipantMergeDataLogService;
import org.openmrs.api.APIException;
import org.openmrs.api.context.Context;
import org.openmrs.serialization.SerializationException;
import org.openmrs.serialization.SimpleXStreamSerializer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

@Service("bahmniParticipantMergeDataLogService")
@Transactional
public class ParticipantMergeDataLogServiceImpl implements ParticipantMergeDataLogService {
	
	private final ParticipantMergeDataLogDao dao;
	
	@Autowired
	public ParticipantMergeDataLogServiceImpl(ParticipantMergeDataLogDao dao) {
		this.dao = dao;
	}
	
	@Override
	public ParticipantMergeDataLog save(ParticipantMergeDataLog log) {
		try {
			log.setSerializedMergedData(Context.getSerializationService().serialize(log.getParticipantMergeLogData(),
			    SimpleXStreamSerializer.class));
		}
		catch (SerializationException e) {
			throw new APIException(String.format(MergeConstants.ERR_PARTICIPANT_DATA_NOT_SERIALIZED, e.getMessage()), e);
		}
		if (log.getCreator() == null) {
			log.setCreator(Context.getAuthenticatedUser());
		}
		if (log.getDateCreated() == null) {
			log.setDateCreated(new Date());
		}
		return dao.save(log);
	}
}
