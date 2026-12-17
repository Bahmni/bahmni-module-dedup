/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api;

import org.openmrs.GlobalProperty;
import org.openmrs.api.context.Context;
import org.openmrs.serialization.SimpleXStreamSerializer;

import java.lang.reflect.Field;

public final class SerializerTestSupport {
	
	private SerializerTestSupport() {
	}
	
	public static void configure() throws Exception {
		SimpleXStreamSerializer serializer = (SimpleXStreamSerializer) Context.getSerializationService()
		        .getDefaultSerializer();
		Field adminService = SimpleXStreamSerializer.class.getDeclaredField("adminService");
		adminService.setAccessible(true);
		adminService.set(serializer, Context.getAdministrationService());
		Context.getAdministrationService().saveGlobalProperty(new GlobalProperty("dedup.serializer.whitelist.types",
		        "org.bahmni.module.dedup.api.model.ParticipantMergeLogData"));
		SimpleXStreamSerializer.setupXStreamSecurity(serializer.getXstream(), Context.getAdministrationService());
	}
	
	public static java.util.List<org.bahmni.module.dedup.api.model.ParticipantMergeLogData> savedParticipantData(
	        org.hibernate.SessionFactory sessionFactory) throws Exception {
		java.util.List<org.bahmni.module.dedup.api.model.ParticipantMergeDataLog> logs = sessionFactory.getCurrentSession()
		        .createQuery("from ParticipantMergeDataLog", org.bahmni.module.dedup.api.model.ParticipantMergeDataLog.class)
		        .list();
		java.util.List<org.bahmni.module.dedup.api.model.ParticipantMergeLogData> result = new java.util.ArrayList<>();
		for (org.bahmni.module.dedup.api.model.ParticipantMergeDataLog log : logs) {
			result.add(Context.getSerializationService().deserialize(log.getSerializedMergedData(),
			    org.bahmni.module.dedup.api.model.ParticipantMergeLogData.class, SimpleXStreamSerializer.class));
		}
		return result;
	}
}
