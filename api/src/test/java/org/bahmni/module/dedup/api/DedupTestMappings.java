/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;

public class DedupTestMappings implements BeanFactoryPostProcessor {
	
	private static final String[] MAPPING_FILES = { "PatientDuplicateSuppression.hbm.xml", "MergeTransactionLog.hbm.xml",
	        "MergeTransactionDetailLog.hbm.xml", "ParticipantMergeDataLog.hbm.xml" };
	
	@Override
	public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
		beanFactory.getBeanDefinition("sessionFactory").getPropertyValues().add("mappingResources", MAPPING_FILES);
	}
}
