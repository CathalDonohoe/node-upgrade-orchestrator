package com.cathaldonohoe.orchestrator.worker;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Guards against the BPMN model and the Java workers drifting apart:
 * every service task job type must have a worker, and vice versa.
 */
class BpmnJobTypesTest {

    private static final String ZEEBE_NS = "http://camunda.org/schema/zeebe/1.0";

    @Test
    void everyServiceTaskHasAWorkerAndEveryWorkerIsUsed() throws Exception {
        assertThat(jobTypesInBpmn()).isEqualTo(jobTypesInCode());
    }

    private Set<String> jobTypesInBpmn() throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        try (InputStream in = getClass().getResourceAsStream("/bpmn/node-upgrade.bpmn")) {
            Document doc = factory.newDocumentBuilder().parse(in);
            NodeList defs = doc.getElementsByTagNameNS(ZEEBE_NS, "taskDefinition");
            Set<String> types = new HashSet<>();
            for (int i = 0; i < defs.getLength(); i++) {
                types.add(((Element) defs.item(i)).getAttribute("type"));
            }
            return types;
        }
    }

    private Set<String> jobTypesInCode() {
        return Arrays.stream(JobTypes.class.getDeclaredFields())
            .filter(f -> Modifier.isStatic(f.getModifiers()) && f.getType() == String.class)
            .map(f -> {
                try {
                    return (String) f.get(null);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            })
            .collect(Collectors.toSet());
    }
}
