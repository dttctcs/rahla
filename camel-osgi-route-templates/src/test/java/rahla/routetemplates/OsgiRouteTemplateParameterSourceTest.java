package rahla.routetemplates;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OsgiRouteTemplateParameterSourceTest {

  /** Stand-in for a Camel context; the source only uses these two methods via reflection. */
  public static class FakeContext {
    private final String status;
    private final List<String> templates;

    FakeContext(String status, String... templates) {
      this.status = status;
      this.templates = List.of(templates);
    }

    public Object getStatus() {
      return status;
    }

    public Object getRouteTemplateDefinition(String id) {
      return templates.contains(id) ? id : null;
    }
  }

  @Test
  void contextWithoutTemplateIsSkipped() {
    assertFalse(OsgiRouteTemplateParameterSource.appliesTo(
        List.of(new FakeContext("Starting", "other")), "tick"));
  }

  @Test
  void contextWithTemplateApplies() {
    assertTrue(OsgiRouteTemplateParameterSource.appliesTo(
        List.of(new FakeContext("Starting", "tick")), "tick"));
  }

  @Test
  void onlyTheStartingContextOfABundleCounts() {
    // two contexts in one Blueprint file: the started one has the template, the starting one not
    assertFalse(OsgiRouteTemplateParameterSource.appliesTo(
        List.of(new FakeContext("Started", "tick"), new FakeContext("Initializing")), "tick"));
    assertTrue(OsgiRouteTemplateParameterSource.appliesTo(
        List.of(new FakeContext("Started"), new FakeContext("Starting", "tick")), "tick"));
  }

  @Test
  void withoutAStartingContextAllAreAsked() {
    assertTrue(OsgiRouteTemplateParameterSource.appliesTo(
        List.of(new FakeContext("Started"), new FakeContext("Stopped", "tick")), "tick"));
  }

  @Test
  void objectWithoutModelApiKeepsOldBehaviour() {
    assertTrue(OsgiRouteTemplateParameterSource.appliesTo(List.of(new Object()), "tick"));
  }
}
