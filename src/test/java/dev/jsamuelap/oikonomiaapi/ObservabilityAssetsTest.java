package dev.jsamuelap.oikonomiaapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// Dashboards y alertas viven como código: un JSON roto o un datasource fuera del contrato solo se ve en Grafana
@DisplayName("Observability assets")
class ObservabilityAssetsTest {

  private static final Path DASHBOARDS = Path.of("observability/grafana/dashboards");
  private static final Path RULES = Path.of("observability/grafana/provisioning/alerting/rules.yaml");

  @Test
  @DisplayName("Should have unique uids and only contract datasources when parsing dashboards")
  void shouldHaveUniqueUidsAndContractDatasourcesWhenParsingDashboards() throws IOException {
    List<JsonNode> dashboards;
    try (Stream<Path> files = Files.list(DASHBOARDS)) {
      dashboards = files.filter(file -> file.toString().endsWith(".json"))
        .map(file -> JsonMapper.builder().build().readTree(file.toFile())).toList();
    }

    assertThat(dashboards).isNotEmpty();
    assertThat(dashboards).extracting(dashboard -> dashboard.path("uid").asString()).doesNotHaveDuplicates()
      .doesNotContain("");
    assertThat(dashboards.stream().flatMap(dashboard -> dashboard.findValues("datasource").stream())
      .filter(JsonNode::isObject).map(datasource -> datasource.path("uid").asString()).distinct().toList())
      .isSubsetOf("prometheus", "loki", "tempo");
  }

  @Test
  @DisplayName("Should have unique uids and only contract datasources when parsing alert rules")
  @SuppressWarnings("unchecked")
  void shouldHaveUniqueUidsAndContractDatasourcesWhenParsingAlertRules() throws IOException {
    Map<String, Object> file;
    try (Reader reader = Files.newBufferedReader(RULES)) {
      file = new Yaml().load(reader);
    }
    List<Map<String, Object>> groups = (List<Map<String, Object>>) file.get("groups");
    List<Map<String, Object>> rules = groups.stream()
      .flatMap(group -> ((List<Map<String, Object>>) group.get("rules")).stream()).toList();

    assertThat(rules).extracting(rule -> rule.get("uid")).doesNotHaveDuplicates().doesNotContainNull();
    assertThat(rules.stream().flatMap(rule -> ((List<Map<String, Object>>) rule.get("data")).stream())
      .map(query -> query.get("datasourceUid")).distinct().toList()).isSubsetOf("prometheus", "loki", "__expr__");
  }
}
