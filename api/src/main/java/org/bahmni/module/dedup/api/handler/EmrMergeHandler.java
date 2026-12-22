/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.handler;

import org.apache.commons.lang3.StringUtils;
import org.bahmni.module.dedup.api.constants.MergeConstants;
import org.bahmni.module.dedup.api.context.ModuleContext;
import org.bahmni.module.dedup.api.service.PatientMergeService;
import org.bahmni.module.dedup.api.spi.MergeHandlerContext;
import org.bahmni.module.dedup.api.spi.PatientMergeHandler;
import org.openmrs.api.APIException;
import org.openmrs.serialization.SerializationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Component("bahmniEmrMergeHandler")
public class EmrMergeHandler implements PatientMergeHandler {
	
	private final PatientMergeService patientMergeService;
	
	private final ModuleContext moduleContext;
	
	@Autowired
	public EmrMergeHandler(PatientMergeService patientMergeService, ModuleContext moduleContext) {
		this.patientMergeService = patientMergeService;
		this.moduleContext = moduleContext;
	}
	
	@Override
	public String getSystem() {
		return MergeConstants.SYSTEM_EMR;
	}
	
	@Override
	public String merge(MergeHandlerContext context) {
		try {
			patientMergeService.mergePatients(context.getPreferred(), context.getNotPreferred(), ignoredAttributes());
		}
		catch (SerializationException e) {
			throw new APIException(String.format(MergeConstants.ERR_EMR_MERGE_NOT_RECORDED, e.getMessage()), e);
		}
		return MergeConstants.INFO_EMR_MERGE_COMPLETED;
	}
	
	private List<String> ignoredAttributes() {
		String configured = moduleContext.getPatientMergeConfig().get(MergeConstants.CONFIG_IGNORE_ATTRIBUTES);
		return Arrays.stream(StringUtils.split(StringUtils.defaultString(configured), ',')).map(String::trim)
		        .filter(StringUtils::isNotEmpty).collect(Collectors.toList());
	}
	
	@Override
	public int getOrder() {
		return Ordered.LOWEST_PRECEDENCE;
	}
}
