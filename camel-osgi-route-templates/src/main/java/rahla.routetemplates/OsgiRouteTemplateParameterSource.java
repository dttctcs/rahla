package rahla.routetemplates;

import lombok.extern.log4j.Log4j2;
import org.apache.camel.spi.RouteTemplateParameterSource;
import org.osgi.framework.Bundle;
import org.osgi.framework.BundleContext;
import org.osgi.framework.ServiceReference;
import org.osgi.service.component.ComponentContext;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.ConfigurationPolicy;
import org.osgi.service.component.annotations.ServiceScope;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import java.util.Dictionary;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Camel {@link RouteTemplateParameterSource} backed by a
 * {@code camel.route.template} factory configuration created by
 * {@link TemplateFileInstaller}. Property keys follow the pattern
 * {@code camel.route.template.<routeId>.<parameterName>}.
 * <p>
 * Camel asks <em>every</em> {@link RouteTemplateParameterSource} in the registry for routes when a
 * context starts, and fails the start if the template is unknown in that context. The service is
 * therefore bundle-scoped: camel-karaf looks it up with the bundle context of the Blueprint XML
 * that hosts the Camel context, so each XML bundle gets its own instance. {@link #routeIds()}
 * only returns routes if a Camel context of that bundle defines the {@code <routeTemplate>}.
 * Consumers that are not Blueprint bundles keep the old behaviour (all routes).
 */
@Component(
    configurationPid = "camel.route.template",
    configurationPolicy = ConfigurationPolicy.REQUIRE,
    scope = ServiceScope.BUNDLE)
@Log4j2
public class OsgiRouteTemplateParameterSource implements RouteTemplateParameterSource {
  public static final String TEMPLATE_PREFIX = "camel.route.template.";

  private String templateId;
  private final Set<String> routeIds = new HashSet<>();
  private final Map<String, Map<String, Object>> parameters = new LinkedHashMap<>();
  private static final String BLUEPRINT_CONTAINER = "org.osgi.service.blueprint.container.BlueprintContainer";
  private BundleContext ownContext;
  private Bundle usingBundle;


  @Activate
  public void activate(ComponentContext cc) {
    Dictionary<String, Object> properties = cc.getProperties();
    ownContext = cc.getBundleContext();
    usingBundle = cc.getUsingBundle();

    templateId = (String) properties.get(RouteTemplateParameterSource.TEMPLATE_ID);
    Enumeration<String> e = properties.keys();
    while (e.hasMoreElements()) {
      String k = e.nextElement();
      if (!k.startsWith(TEMPLATE_PREFIX)) continue;
      String suffix = k.substring(TEMPLATE_PREFIX.length());
      int dot = suffix.lastIndexOf('.');
      if (dot <= 0 || dot == suffix.length() - 1) {
        log.warn("Skipping malformed template parameter key: {}", k);
        continue;
      }
      String routeId = suffix.substring(0, dot);
      String parameterName = suffix.substring(dot + 1);
      routeIds.add(routeId);
      Map<String, Object> parameter = parameters
              .computeIfAbsent(routeId, s -> new HashMap<>());
      parameter.put(parameterName, properties.get(k));
      parameter.put("routeId", routeId);
    }
  }


  @Override
  public Map<String, Object> parameters(String routeId) {
    Map<String, Object> source = parameters.get(routeId);
    if (source == null) {
      throw new IllegalArgumentException("Unknown routeId: " + routeId);
    }
    HashMap<String, Object> res = new HashMap<>(source);
    res.put(RouteTemplateParameterSource.TEMPLATE_ID, templateId);
    return res;
  }

  @Override
  public Set<String> routeIds() {
    List<Object> contexts = blueprintCamelContexts();
    if (contexts == null || appliesTo(contexts, templateId)) {
      return new HashSet<>(routeIds);
    }
    log.debug("Template {} is not defined in any Camel context of bundle {}, skipping routes {}",
        templateId, usingBundle.getSymbolicName(), routeIds);
    return new HashSet<>();
  }

  /**
   * Whether the routes belong into one of the given Camel contexts: those that are initializing or
   * starting right now are asked first (Camel creates template routes in doInit()), then all of them.
   */
  static boolean appliesTo(Collection<?> contexts, String templateId) {
    List<Object> starting = new ArrayList<>();
    for (Object ctx : contexts) {
      if (isStarting(ctx)) starting.add(ctx);
    }
    for (Object ctx : starting.isEmpty() ? contexts : starting) {
      if (definesTemplate(ctx, templateId)) return true;
    }
    return false;
  }

  /** The Camel contexts of the consuming Blueprint bundle, or {@code null} if it has none. */
  private List<Object> blueprintCamelContexts() {
    if (usingBundle == null || ownContext == null) return null;
    ServiceReference<?>[] registered = usingBundle.getRegisteredServices();
    if (registered == null) return null;
    for (ServiceReference<?> ref : registered) {
      Object classes = ref.getProperty("objectClass");
      if (!(classes instanceof String[]) || !List.of((String[]) classes).contains(BLUEPRINT_CONTAINER)) {
        continue;
      }
      Object container = ownContext.getService(ref);
      if (container == null) return null;
      try {
        List<Object> contexts = new ArrayList<>();
        Method ids = container.getClass().getMethod("getComponentIds");
        Method metadata = container.getClass().getMethod("getComponentMetadata", String.class);
        Method instance = container.getClass().getMethod("getComponentInstance", String.class);
        for (Object id : (Collection<?>) ids.invoke(container)) {
          // only components whose declared runtime class is a CamelContext: getComponentInstance on
          // anything else could create prototype beans or block on service references
          Object md = metadata.invoke(container, id);
          Class<?> runtime = runtimeClass(md);
          if (runtime != null && implementsCamelContext(runtime)) {
            contexts.add(instance.invoke(container, id));
          }
        }
        return contexts.isEmpty() ? null : contexts;
      } catch (ReflectiveOperationException | RuntimeException e) {
        log.warn("Cannot inspect Blueprint container of bundle {}, applying template {} unfiltered: {}",
            usingBundle.getSymbolicName(), templateId, e.toString());
        return null;
      } finally {
        ownContext.ungetService(ref);
      }
    }
    return null;
  }

  private static Class<?> runtimeClass(Object metadata) {
    if (metadata == null) return null;
    try {
      Object c = metadata.getClass().getMethod("getRuntimeClass").invoke(metadata);
      return c instanceof Class ? (Class<?>) c : null;
    } catch (ReflectiveOperationException e) {
      return null;
    }
  }

  private static boolean implementsCamelContext(Class<?> c) {
    for (Class<?> k = c; k != null; k = k.getSuperclass()) {
      for (Class<?> i : k.getInterfaces()) {
        if (i.getName().equals("org.apache.camel.CamelContext") || implementsCamelContext(i)) return true;
      }
    }
    return false;
  }

  private static boolean isStarting(Object ctx) {
    try {
      Object status = ctx.getClass().getMethod("getStatus").invoke(ctx);
      // template routes are created in doInit(), i.e. while the context is Initializing
      return status != null && ("Initializing".equals(status.toString()) || "Starting".equals(status.toString()));
    } catch (ReflectiveOperationException e) {
      return false;
    }
  }

  private static boolean definesTemplate(Object ctx, String templateId) {
    try {
      return ctx.getClass().getMethod("getRouteTemplateDefinition", String.class).invoke(ctx, templateId) != null;
    } catch (ReflectiveOperationException e) {
      // not a model context (cannot tell): keep the old behaviour
      return true;
    }
  }
}
