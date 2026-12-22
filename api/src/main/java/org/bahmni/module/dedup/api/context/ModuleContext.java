/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.context;

import org.openmrs.User;

import java.util.Map;

public interface ModuleContext {
	
	User getAuthenticatedUser();
	
	boolean hasPrivilege(String privilege);
	
	Map<String, String> getPatientMergeConfig();
}
