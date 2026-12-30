/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.context;

import org.bahmni.module.dedup.api.constants.MergeConstants;
import org.bahmni.module.dedup.api.context.impl.ModuleContextImpl;
import org.junit.jupiter.api.Test;
import org.openmrs.GlobalProperty;
import org.openmrs.api.APIException;
import org.openmrs.api.context.Context;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleContextImplTest extends BaseModuleContextSensitiveTest {
	
	private final ModuleContextImpl moduleContext = new ModuleContextImpl();
	
	private void setConfig(String json) {
		Context.getAdministrationService()
		        .saveGlobalProperty(new GlobalProperty(MergeConstants.GP_PATIENT_MERGE_CONFIG, json));
	}
	
	@Test
	void getPatientMergeConfig_shouldBeEmptyWhenThePropertyIsUnsetOrBlank() {
		assertTrue(moduleContext.getPatientMergeConfig().isEmpty());
		
		setConfig("  ");
		
		assertTrue(moduleContext.getPatientMergeConfig().isEmpty());
	}
	
	@Test
	void getPatientMergeConfig_shouldReadTheJsonObjectAsAMapOfStrings() {
		setConfig("{\"ignoreAttributes\": \"phoneNumber,email\"}");
		
		Map<String, String> config = moduleContext.getPatientMergeConfig();
		
		assertEquals("phoneNumber,email", config.get(MergeConstants.CONFIG_IGNORE_ATTRIBUTES));
	}
	
	@Test
	void getPatientMergeConfig_shouldReadTheSameTypeActiveOrdersSwitch() {
		setConfig("{\"cannotHaveSameTypeActiveOrders\": \"true\"}");
		
		assertEquals("true",
		    moduleContext.getPatientMergeConfig().get(MergeConstants.CONFIG_CANNOT_HAVE_SAME_TYPE_ACTIVE_ORDERS));
	}
	
	@Test
	void getPatientMergeConfig_shouldRejectJsonThatIsNotAnObjectOfStrings() {
		setConfig("not json");
		assertThrows(APIException.class, moduleContext::getPatientMergeConfig);
		
		setConfig("[\"phoneNumber\"]");
		assertThrows(APIException.class, moduleContext::getPatientMergeConfig);
	}
}
