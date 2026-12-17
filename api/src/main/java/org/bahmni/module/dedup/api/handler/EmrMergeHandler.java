/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.handler;

import org.bahmni.module.dedup.api.constants.MergeConstants;
import org.bahmni.module.dedup.api.service.PatientMergeService;
import org.bahmni.module.dedup.api.spi.MergeHandlerContext;
import org.bahmni.module.dedup.api.spi.PatientMergeHandler;
import org.openmrs.api.APIException;
import org.openmrs.serialization.SerializationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;

@Component("bahmniEmrMergeHandler")
public class EmrMergeHandler implements PatientMergeHandler {
	
	private final PatientMergeService patientMergeService;
	
	@Autowired
	public EmrMergeHandler(PatientMergeService patientMergeService) {
		this.patientMergeService = patientMergeService;
	}
	
	@Override
	public String getSystem() {
		return MergeConstants.SYSTEM_EMR;
	}
	
	@Override
	public String merge(MergeHandlerContext context) {
		try {
			patientMergeService.mergePatients(context.getPreferred(), context.getNotPreferred(),
			    MergeConstants.ATTRIBUTES_NOT_OVERRIDDEN);
		}
		catch (SerializationException e) {
			throw new APIException(String.format(MergeConstants.ERR_EMR_MERGE_NOT_RECORDED, e.getMessage()), e);
		}
		return MergeConstants.INFO_EMR_MERGE_COMPLETED;
	}
	
	@Override
	public int getOrder() {
		return Ordered.LOWEST_PRECEDENCE;
	}
}
