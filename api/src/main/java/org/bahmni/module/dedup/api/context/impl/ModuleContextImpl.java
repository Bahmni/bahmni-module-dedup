/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.context.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.lang3.StringUtils;
import org.bahmni.module.dedup.api.constants.MergeConstants;
import org.bahmni.module.dedup.api.context.ModuleContext;
import org.openmrs.User;
import org.openmrs.api.APIException;
import org.openmrs.api.context.Context;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Map;

@Component("dedupModuleContext")
public class ModuleContextImpl implements ModuleContext {
	
	private final ObjectMapper objectMapper = new ObjectMapper();
	
	@Override
	public User getAuthenticatedUser() {
		return Context.getAuthenticatedUser();
	}
	
	@Override
	public boolean hasPrivilege(String privilege) {
		return Context.hasPrivilege(privilege);
	}
	
	@Override
	public Map<String, String> getPatientMergeConfig() {
		String json = Context.getAdministrationService().getGlobalProperty(MergeConstants.GP_PATIENT_MERGE_CONFIG);
		if (StringUtils.isBlank(json)) {
			return Collections.emptyMap();
		}
		try {
			return objectMapper.readValue(json, new TypeReference<Map<String, String>>() {});
		}
		catch (JsonProcessingException e) {
			throw new APIException(
			        String.format(MergeConstants.ERR_MERGE_CONFIG_INVALID, MergeConstants.GP_PATIENT_MERGE_CONFIG), e);
		}
	}
}
