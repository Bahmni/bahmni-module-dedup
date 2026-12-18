/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.context.impl;

import org.bahmni.module.dedup.api.context.ModuleContext;
import org.openmrs.User;
import org.openmrs.api.context.Context;
import org.springframework.stereotype.Component;

@Component("dedupModuleContext")
public class ModuleContextImpl implements ModuleContext {
	
	@Override
	public User getAuthenticatedUser() {
		return Context.getAuthenticatedUser();
	}
	
	@Override
	public boolean hasPrivilege(String privilege) {
		return Context.hasPrivilege(privilege);
	}
}
