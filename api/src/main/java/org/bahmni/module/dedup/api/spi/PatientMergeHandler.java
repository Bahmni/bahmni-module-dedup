/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.spi;

import org.bahmni.module.dedup.api.constants.MergeConstants;
import org.springframework.core.Ordered;

public interface PatientMergeHandler extends Ordered {
	
	String getSystem();
	
	String merge(MergeHandlerContext context);
	
	default void compensate(MergeHandlerContext context) {
		throw new UnsupportedOperationException(String.format(MergeConstants.ERR_COMPENSATION_UNSUPPORTED, getSystem()));
	}
}
