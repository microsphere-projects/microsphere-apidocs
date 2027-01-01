/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.microsphere.apidocs.springfox.documentation.dubbo.beans.factory;

import io.microsphere.apidocs.springfox.documentation.dubbo.compiler.JdkCompiler;
import io.microsphere.apidocs.springfox.documentation.spring.web.generator.ControllerSourceCodeGenerator;
import io.microsphere.logging.Logger;
import org.apache.dubbo.config.spring.ServiceBean;
import org.springframework.beans.BeansException;
import org.springframework.beans.MutablePropertyValues;
import org.springframework.beans.factory.BeanClassLoaderAware;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.config.RuntimeBeanReference;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;

import java.util.List;

import static io.microsphere.logging.LoggerFactory.getLogger;
import static io.microsphere.spring.beans.factory.support.BeanRegistrar.registerBeanDefinition;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Stream.of;
import static org.springframework.util.ClassUtils.resolveClassName;

/**
 * {@link BeanDefinitionRegistryPostProcessor} for API service Swagger documentation
 *
 * @author <a href="mailto:mercyblitz@gmail.com">Mercy</a>
 * @since 1.0.0
 */
public class ApiServiceDocumentBeanDefinitionProcessor implements BeanDefinitionRegistryPostProcessor,
        BeanFactoryPostProcessor, BeanClassLoaderAware, InitializingBean, DisposableBean {

    private static final Logger logger = getLogger(ApiServiceDocumentBeanDefinitionProcessor.class);

    private static final String SERVICE_BEAN_CLASS_NAME = ServiceBean.class.getName();

    private BeanDefinitionRegistry registry;

    private ClassLoader classLoader;

    private JdkCompiler jdkCompiler;

    private final ObjectProvider<ControllerSourceCodeGenerator> controllerSourceCodeGeneratorProvider;

    public ApiServiceDocumentBeanDefinitionProcessor(ObjectProvider<ControllerSourceCodeGenerator> controllerSourceCodeGeneratorProvider) {
        this.controllerSourceCodeGeneratorProvider = controllerSourceCodeGeneratorProvider;
    }

    @Override
    public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) throws BeansException {
        this.registry = registry;
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        findDubboServiceBeanDefinitions().forEach(this::processDubboServiceBeanDefinition);
        registerGeneratedBeanDefinitions();
    }

    private void processDubboServiceBeanDefinition(BeanDefinition dubboServiceBeanDefinition) {
        MutablePropertyValues propertyValues = dubboServiceBeanDefinition.getPropertyValues();
        Class<?> dubboInterfaceClass = resolveDubboInterfaceClass(propertyValues);
        String dubboProviderBeanName = resolveDubboProviderBeanName(propertyValues);
        Class<?> dubboProviderClass = resolveDubboProviderClass(dubboProviderBeanName);
        controllerSourceCodeGeneratorProvider.forEach(generator -> {
            try {
                String sourceCode = generator.generate(dubboInterfaceClass, dubboProviderClass, dubboProviderBeanName);
                jdkCompiler.compile(sourceCode);
            } catch (Throwable e) {
                // Batch mode will not throw any exception or error
                logger.error("Generating or compiling code failed for interface: '{}' and implementation: '{}'", dubboInterfaceClass.getName(),
                        dubboProviderClass.getName(), e);
            }
        });
    }

    private void registerGeneratedBeanDefinitions() {
        try {
            jdkCompiler.batchCompile().forEach(this::registerGeneratedBeanDefinition);
        } catch (Throwable e) {
            logger.error(e.getMessage(), e);
        }
    }

    private void registerGeneratedBeanDefinition(Class<?> generatedClass) {
        registerBeanDefinition(registry, generatedClass);
    }

    private Class<?> resolveDubboInterfaceClass(MutablePropertyValues propertyValues) {
        String dubboInterfaceClassName = (String) propertyValues.get("interface");
        return resolveClassName(dubboInterfaceClassName, classLoader);
    }

    private String resolveDubboProviderBeanName(MutablePropertyValues propertyValues) {
        RuntimeBeanReference reference = (RuntimeBeanReference) propertyValues.get("ref");
        String dubboProviderBeanName = reference.getBeanName();
        return dubboProviderBeanName;
    }

    private Class<?> resolveDubboProviderClass(String dubboProviderBeanName) {
        BeanDefinition dubboServiceBeanDefinition = registry.getBeanDefinition(dubboProviderBeanName);
        String dubboProviderBeanClassName = dubboServiceBeanDefinition.getBeanClassName();
        return resolveClassName(dubboProviderBeanClassName, classLoader);
    }

    protected List<BeanDefinition> findDubboServiceBeanDefinitions() {
        return of(registry.getBeanDefinitionNames()).map(registry::getBeanDefinition).filter(this::isDubboServiceBeanDefinition)
                .collect(toList());
    }

    private boolean isDubboServiceBeanDefinition(BeanDefinition beanDefinition) {
        return SERVICE_BEAN_CLASS_NAME.equals(beanDefinition.getBeanClassName());
    }

    @Override
    public void setBeanClassLoader(ClassLoader classLoader) {
        this.classLoader = classLoader;
        this.jdkCompiler = new JdkCompiler(classLoader);
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        this.jdkCompiler.init();
        this.jdkCompiler.enableBatch();
    }

    @Override
    public void destroy() throws Exception {
        this.jdkCompiler.destroy();
    }
}
