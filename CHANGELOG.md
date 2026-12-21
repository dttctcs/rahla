# 1.4.1 (unreleased)

### Build

* Two maintained release lines: 1.4 (`main`, Karaf 4.5) and 1.3 (`release/1.3`, Karaf 4.4). Renovate opens PRs against both branches (on `release/1.3` Karaf stays below 4.5 and Camel stays on 4.18.x). The nightly auto-release checks each branch separately. Renovate branches are now named `renovate/<base>-…`. `latest` is set only on images built from `main`, and every release also gets a `<major>.<minor>` tag (`1.4`, `1.3`). Dependency-Track gets one project per line (`oss/rahla-1.4`, `oss/rahla-1.3`), so `keep-versions` and `is-latest` act within a line

# 1.4.0 (2026-12-10)

### Bug Fixes

* Route-template YAMLs no longer break unrelated Camel contexts: Camel asks every `RouteTemplateParameterSource` in the registry for routes when a context starts, so a YAML was applied to *all* contexts in the container and each one without the matching `<routeTemplate>` failed with `Cannot find RouteTemplate with id …`. `OsgiRouteTemplateParameterSource` is now bundle-scoped and only hands out routes to a Blueprint bundle whose initializing Camel context defines the template (also correct for two contexts in one file). Non-Blueprint contexts keep the old behaviour

### Dependency Updates

* Karaf `4.4.12` → `4.5.0`: `etc/custom.properties` follows Karaf 4.5's `config.properties` (package versions `4.5.0`, new `javax.annotation*` exports); the `spring-legacy` features repo no longer exists and is dropped from the assembly; the assembly's OSGi execution environment is `JavaSE-21` (the 4.5 plugin rejects 17). pax-logging stays `2.3.5` (matches Karaf 4.5.0)
* Jackson `2.22.4` → `2.23.0` (`jackson-annotations` 2.23, `woodstox-core` 7.3.0; blacklist ranges moved along)
* Jetty `12.1.15` → `12.1.16`; `jetty-client`, `jetty-xml` and `jetty-ee-webapp` (now plain `mvn:` bundles from Karaf's Jetty 12.1.14) are lifted to `${jetty.version}` too
* OpenTelemetry SDK autoconfigure `1.67.0` → `1.68.0`
* felix fileinstall (compile API) `3.7.4` → `3.7.6`
* JUnit Jupiter `5.14.4` → `5.14.5`, maven-surefire-plugin `3.5.6` → `3.6.1`
* `ghcr.io/linuxserver/baseimage-alpine:3.24` → `@sha256:a57dfeed7fa7f1c4ae4586fc6ec694bd8d05e5874ed6e8cb77cc245899e26b64`
* CI: `sigstore/cosign-installer` `v4.1.2` → `v4.1.4`

# 1.3.13 (2026-11-11)

### Breaking

* **No servlet container in the boot set any more:** `pax-web-http-undertow` (pax-web 8, Undertow 2.2 / javax) and the OSGi `jolokia` feature are gone from `<bootFeatures>`. The base image no longer provides the OSGi `HttpService` / HTTP whiteboard; nothing listens on 8181 except Jolokia (see below). Services that need pax-web add `pax-web-http-undertow` (or `-jetty`) to their own `features.xml`. Reason: pax-web 8 is frozen on javax servers (Undertow 2.2, Jetty 9.4 EOL, Tomcat 9) and clashed with Camel 4's jakarta `camel-undertow` (the 1.3.6 known issue — gone now)
* **Jetty is the default REST server again:** `<restConfiguration component="jetty" …/>` with `<feature>camel-jetty</feature>` (Jetty 12.1, jakarta). Undertow is not shipped; `camel-undertow` stays installable for whoever adds it explicitly. README, `migration.md` and the `rahla-developer` skill are updated

### Improvements

* Jolokia runs as a JVM agent (`org.jolokia:jolokia-agent-jvm` `2.6.5`, replaces the OSGi bundle `jolokia-osgi` 1.7.3): still `http://<host>:8181/jolokia`, still HTTP basic auth against the Karaf JAAS realm (`authMode=jaas,realm=karaf`). Wired through `KARAF_SYSTEM_OPTS` in the `Dockerfile` like the Prometheus and OpenTelemetry agents — overriding `KARAF_SYSTEM_OPTS` without the agent turns Jolokia off. Jolokia 2 speaks protocol 8.x; `etc/org.jolokia.osgi.cfg` is no longer read
* `camel-jetty` runs on Jetty `12.1.15` instead of the `12.1.6` pinned in camel-karaf 4.18.4's features descriptor: `assembly/src/main/filtered-resources/features-processing.xml` (`<bundleReplacements>`, new `jetty.version` property, tracked by Renovate) is merged with the blacklist into `etc/org.apache.karaf.features.xml`, so it also applies to runtime feature installs

### Bug Fixes

* `GroovyBundleDeployer`: deadlock that could freeze the whole container during a feature install (no further bundle starts, SSH shell hangs). A placeholder was recompiled via `bundle.update()`, i.e. inside Felix' bundle lock, while the Groovy compiler needs Felix' global lock for dynamic imports — and fileinstall / the features service hold that lock while waiting for the bundle. The source is now compiled first and handed to `bundle.update(stream)`
* `GroovyBundleDeployer`: a recompiled bundle that could not start because its packages were briefly unresolvable (feature refresh in progress) was remembered as "failed, not retrying until the file changes"; the Blueprint XML using it stayed `Installed`. Only real compile errors are remembered now, a start that fails is retried on the next bundle event

# 1.3.12 (2026-11-08)

### Dependency Updates

* Renovate: Update ghcr.io/linuxserver/baseimage-alpine:3.24 Docker digest to 7315b19
* `ghcr.io/linuxserver/baseimage-alpine:3.24` → `@sha256:7315b19a32460a84b4474993ef33065483ffec792fbc70dbe12eab918aa2bbf4` (was `ghcr.io/linuxserver/baseimage-alpine:3.24@sha256:d07ad0eb9e65feb40ded2125e17ad8e1b33228b3cf480567378c8042ef0a8b2d`)

# 1.3.11 (2026-11-07)

### Dependency Updates

* Renovate: Update eclipse-temurin:21.0.13_9-jre-alpine-3.24 Docker digest to ac05c3c
* `eclipse-temurin:21.0.13_9-jre-alpine-3.24` → `@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474` (was `eclipse-temurin:21.0.13_9-jre-alpine-3.24@sha256:82cf3d9ccbe1ed46252008d51b2f2329e6b9e8a2f4394c4bebefc3ea7f4b1372`)

# 1.3.10 (2026-11-04)

### Improvements

* Docker Hub page is maintained by CI now: `build.yaml` (job `dockerhub-description`, on `main` and tags) publishes the README as the repository overview — relative links rewritten to the public GitHub mirror — plus a short description
* Dependency-Track: the released version is uploaded with `isLatest`, and all other `datatactics/rahla` versions are set inactive (`dtrack-upload` inputs `is-latest` / `deactivate-other-versions`)

# 1.3.9 (2026-11-03)

### Improvements

* Images are signed with cosign (key in `cosign.pub`, verify with `cosign verify --key cosign.pub docker.io/datatactics/rahla:<tag>`) and carry SLSA provenance + SBOM attestations
* Base image and JRE are digest-pinned: `ghcr.io/linuxserver/baseimage-alpine:3.24@sha256:…` and the JRE now comes from `eclipse-temurin:21.0.13_9-jre-alpine-3.24@sha256:…` (`COPY --from`) instead of a hand-maintained wget/ESUM/gpg block. Renovate updates both in one automerged PR; a nightly job cuts a patch release when only Renovate commits landed since the last tag
* CI pushes images only from `main` and release tags — other branches (e.g. `renovate/*`) are built as a gate but no longer overwrite `latest`

### Dependency Updates

* Temurin JRE `21.0.12+8 > 21.0.13+9`

# 1.3.8 (2026-11-03)

# 1.3.7 (2026-10-28)

### Improvements

* README/skill: how to keep Groovy classes in a deploy subdirectory — a dedicated `org.apache.felix.fileinstall-<name>.cfg` for that folder (filter `.*\\.groovy`), optionally `subdir.mode=skip` on the parent. Documented why `subdir.mode=recurse` is not the default and should not be used: XML/features bundles are named after the file, so same-named files in two folders replace each other (tested: a sub-`features.xml` replaced the top-level one and uninstalled Camel); and that fileinstall's default `subdir.mode=jar` installs each subdirectory as a useless exploded-jar bundle

### Bug Fixes

* `GroovyBundleDeployer`: a Blueprint XML that landed in an earlier fileinstall scan than the Groovy classes it uses could stay `INSTALLED` for good. Placeholder bundles are recompiled asynchronously; when that happened while fileinstall's scan was still running, the scan cleared its "state changed" flag afterwards and never retried the XML (only a `touch` helped). After recompiling placeholders the deployer now resolves and starts every bundle that is `INSTALLED`, persistently started, within the start level and not a fragment or placeholder. The gap came with the deployer in 1.3.6; `GroovyBeanFactory` XMLs only waited for an OSGi service and were not affected

# 1.3.6 (2026-10-27)

### Security

* **Karaf `4.4.11 > 4.4.12`** — fixes the Karaf advisories of 2026-09-28: CVE-2026-92142 (JMX RBAC bypass via MBean lifecycle operations), CVE-2026-91012 (path traversal in the config service / `config:*`), CVE-2026-91085 (shell ACLs fail open for unmatched commands), CVE-2026-91048 (`jdbc:ds-create` → RCE for viewer-role users), CVE-2026-91006 (shell injection via `instance` `javaOpts`), CVE-2026-90979 (LDAP filter injection in the JAAS LDAP module). 4.4.12 tightens the shipped ACLs (`jmx.acl.cfg`: `createMBean`/`registerMBean`/`unregisterMBean = admin`; `config:install`, `feature:repo-add -i`/`repo-remove -u` and all mutating `instance:*` commands now need `admin`; new `org.apache.karaf.command.acl.instance.cfg`; the `jdbc` feature now ships `org.apache.karaf.command.acl.jdbc.cfg`)
* **Apache Camel `4.18.2 > 4.18.4`** — the newest release with a published Karaf features descriptor (`org.apache.camel.karaf:apache-camel`). Fixes the 4.18.3/4.18.4 advisories, among them CVE-2026-59230 (camel-mail MIME header injection), CVE-2026-78329 (camel-undertow header filter), CVE-2026-46584 (camel-mail SMTP session properties), CVE-2026-46453 (camel-elasticsearch header bypass), CVE-2026-56139 (camel-undertow `muteException` default), CVE-2026-42527 (permissive `ObjectInputFilter`). **Not yet fixed:** the 2026-10-16 batch (CVE-2026-78162, -83531, -78165, -78164, -85250, -85251, -85313, -85314, …) needs Camel 4.18.5, for which camel-karaf has not published features yet (apache/camel-karaf#760) — follow-up bump once `org.apache.camel.karaf:apache-camel:4.18.5` is on Maven Central

### Improvements

* Groovy files are OSGi bundles now: `rahla.groovy.GroovyBundleDeployer` (fileinstall `ArtifactUrlTransformer` + `rahla-groovy:` URL handler, modelled on Karaf's blueprint deployer) compiles every `*.groovy` in a deploy directory with the Groovy compiler into a bundle `rahla.groovy.<file>` — exported packages, `DynamicImport-Package: *`, version qualifier = source hash, `Rahla-Groovy-Source` header. Classes are addressable as plain `<bean class="…"/>`; editing the file updates the bundle (dependent Blueprint contexts restart), deleting it uninstalls. Deploy order is irrelevant: a source whose imports are not available yet becomes a class-less placeholder bundle with `Import-Package` on the missing packages (`Rahla-Groovy-Status: unresolved`, visible in `bundle:diag`) and is recompiled in place as soon as they appear. `rahla.api.GroovyBeanFactory` is untouched and keeps working in parallel
* Reactor gained a test setup (JUnit `5.14.4`, surefire `3.5.6`, managed in the parent pom); `rahla` ships the first unit tests (`GroovyBundleBuilderTest`, `GroovyBundleDeployerTest`)
* New `examples/local/`: a runnable, Docker-free example (features descriptor + one Groovy file holding four classes + a Blueprint REST context) with a README covering start, hot reload, deploy order and the Karaf shell commands to inspect the generated bundle
* New `examples/redis/` and `examples/janusgraph/`: tested replacements for the removed `JedisSource` / `GraphSource` (features.xml + Groovy bean + `.cfg` + Blueprint REST demo), each with a README; the steps are in `migration.md` 1.3.6. The JanusGraph recipe builds the old graphsource bundle's single classloader at runtime with `wrap:` fragments (`Fragment-Host`) instead of a custom jar
* `rahla-developer` skill: the REST DSL snippet used the Camel 3 attribute `<get uri="…">`, which Camel 4 rejects with `cvc-complex-type.3.2.2` — corrected to `path`

### Deprecations

* `rahla.api.GroovyBeanFactory` (and `GroovyBeanFactoryImpl`) is `@Deprecated`: every `createBean(url)` call now logs a warning naming the URL. Replacement: put the `.groovy` file at the top level of the deploy directory (with a `package`) and wire the class as `<bean class="…"/>` — the bundle deployer compiles it. Beans that relied on the `BundleContext` constructor get the context via `FrameworkUtil.getBundle(getClass()).getBundleContext()`. README examples now use `<bean class>`

### Bug Fixes

* `GroovyBundleDeployer`: a placeholder bundle whose packages became available but whose source then failed to compile was recompiled on every subsequent bundle event — tens of thousands of identical log lines per minute. The failed source revision (SHA-256) is now remembered per location and only retried once the file changes
* `assembly/pom.xml` `<blacklistedBundles>` rewritten for Karaf 4.4.12 / camel-karaf 4.18.4: the old entries (jackson 2.20/2.20.1, undertow 2.2.37, pax-logging 2.3.0, woodstox 7.0.0) matched nothing any more, so installing any Camel feature started Karaf's `jackson` feature (2.22.2) next to Rahla's Jackson, and `camel-groovy` started Groovy 4.0.32 next to Rahla's 4.0.33. The list now blacklists every jackson-core/-databind/-dataformat-xml/-dataformat-yaml/-datatype-jsr310 version except `${jackson2.version}` (by range, both sides), jackson-annotations below 2.22, woodstox-core below 7.2.0, stax2-api below `${stax2-api.version}` and groovy/groovy-xml below `${groovy.version}` — at runtime exactly one copy of each is active. pax-logging needs no entry (Karaf 4.4.12 and Rahla both ship 2.3.5)
* Known issue, not fixable via the blacklist: `camel-undertow` (Camel 4, jakarta) needs Undertow 2.3.x, pax-web 8 needs 2.2.x (javax). After `camel-undertow` is installed, the feature refresh rewires `pax-web-undertow` (imports `io.undertow.*;version="[2.2,3)"`) to Undertow 2.3.24 → `Default404Servlet does not implement jakarta.servlet.Servlet`, the pax-web port 8181 (Jolokia) answers 404. Camel routes are unaffected. Use `camel-jetty` for REST instead of `camel-undertow`

### Dependency Updates

* Dependencies: Jackson `2.22.1 > 2.22.4`, stax2-api `4.3.0 > 4.3.2`, gremlin (groovy/driver/core/shaded) `3.8.1 > 3.8.2`, commons-collections4 `4.5.0 > 4.6.0`, opentelemetry-sdk-extension-autoconfigure `1.64.0 > 1.67.0`, lombok `1.18.46 > 1.18.48`, maven-compiler-plugin `3.15.0 > 3.16.0`, maven-install-plugin `3.1.4 > 3.2.0`, maven-deploy-plugin `3.1.4 > 3.2.0`
* pax-logging: `2.3.4 > 2.3.5` (aligned with Karaf 4.4.12, which ships 2.3.5 itself — otherwise `etc/startup.properties` starts two pax-logging-api/-log4j2 versions side by side)
* `etc/custom.properties`: the `org.osgi.framework.system.packages.extra` versions of `org.apache.karaf.jaas.boot*` / `org.apache.karaf.diagnostic.core*` follow Karaf (`4.4.12`)

### Removals

* **Fradi / Siddhi removed** (EOL since 1.2.0): the `fradi` module, the `fradi` Karaf feature and all `io.siddhi` dependencies are gone. `*.siddhi` files in `/config/deploy` are no longer loaded and `rahla.components.fradi.FradiComponent` no longer exists — migrate to `camel-mybatis`, `camel-stream` or another supported Camel component
* The extra Maven repository `dtacs` (`https://mvn.datatactics.dev`, only needed for the patched Siddhi artifacts) is gone; everything resolves from Maven Central. The old host no longer existed — every lookup there returned 404
* `guava` dropped from the parent's dependency management — only Fradi used it
* Groovy shading leftovers removed from the `rahla` bundle: `META-INF/groovy/org.codehaus.groovy.runtime.ExtensionModule` (module `groovy-multi` 4.0.25, listing Swing/NIO extensions that are not even shipped), `META-INF/groovy/org.codehaus.groovy.source.Extensions`, `META-INF/services/{javax.script.ScriptEngineFactory, org.apache.groovy.json.FastStringServiceFactory, org.codehaus.groovy.transform.ASTTransformation}` and the antlr4/asm licence files — relics of the shaded-Groovy era (Feb 2025). Verified in the container for `GroovyBeanFactory`, bundle-deployed `<bean class>` and inline `<groovy>`: JsonSlurper/JsonOutput, `Date.format`, `LocalDate.format`/`+`, XmlSlurper, `XmlUtil`, `groovy.sql.Sql` all work without them
* **`jedissource` and `graphsource` removed**: the modules, their Karaf features (`installedFeatures` in the assembly) and the `jedis`, `janusgraph-driver`, `gremlin-*` and `commons-configuration2` dependencies are gone. `rahla.jedissource-*.cfg` / `rahla.graphsource-*.cfg` no longer publish a service, and a `<reference interface="rahla.jedissource.JedisSource">` / `rahla.graphsource.GraphSource` never resolves. Replacement: a Groovy bean in the deploy directory plus a `features.xml` — see `examples/redis/`, `examples/janusgraph/` and `migration.md` (1.3.6)
* **Loki appender removed** (deprecated since 1.3.5): the `loki-appender` module, its bundle in the `rahla-logging` feature, the `pl.tkowalcz.tjahzi` and `disruptor` dependencies, and the commented-out `<Loki>` block, the `packages="pl.tkowalcz.tjahzi.log4j2"` attribute and the `rahla.log.loki.*` properties in `etc/log4j2.xml`. A custom `log4j2.xml` that still declares `<Loki …/>` must drop it — ship logs with the OpenTelemetry logs exporter (`OTEL_LOGS_EXPORTER`) or let the platform scrape the JSON console log


# 1.3.5 (2026-08-10)

### Improvements

* CI: releases can be cut from the Forgejo UI — `.forgejo/workflows/release.yaml` is a `workflow_dispatch` workflow (inputs: release version, next development version, dry run) that dates the `CHANGELOG.md` section being released (`# 1.3.5 (unreleased)` → `# 1.3.5 (YYYY-MM-DD)`, plus a fresh `(unreleased)` section for the next version), then runs `mvn release:prepare` and pushes the `vX.Y.Z` tag; requires the secret `RELEASE_TOKEN` (a PAT), because Forgejo does not trigger workflows from pushes authored with the built-in token. Running `mvn release:prepare` locally still works unchanged
* CI: new `forgejo-release` job in `.forgejo/workflows/build.yaml` creates a release on `repo.datatactics.dev` from the matching `CHANGELOG.md` section on every `v*` tag — until now only the GitHub mirror got a release object, since Forgejo ignores `.github/workflows/` while `.forgejo/` exists
* `features/rahla`: dropped the Undertow HOTFIX pin — pax-web `8.0.35` ships `2.2.39.Final` itself, so the assembly no longer stages two Undertow versions side by side

### Dependency Updates

* Loki appender (`pl.tkowalcz.tjahzi`): `0.9.42 > 0.9.43`
* JRE (Temurin): `jdk-21.0.11+10 > jdk-21.0.12+8`
* opentelemetry agent: `2.26.1 > 2.30.0`
* opentelemetry-sdk-extension-autoconfigure: `1.63.0 > 1.64.0`
* Groovy: `4.0.32 > 4.0.33`
* Jackson: `2.22.0 > 2.22.1`

### Deprecations

* `loki-appender` (Grafana Loki Log4j2 appender) is deprecated — retained and still dependency-bumped, but new or additional log shipping should use the OpenTelemetry logs exporter (`OTEL_LOGS_EXPORTER`) instead of the `<Loki/>` appender.

# 1.3.4 (2026-07-06)

### Improvements

* CI: Forgejo build workflow moved to `.forgejo/workflows/`; push mirror to `github.com/dttctcs/rahla` with a workflow that creates a GitHub Release from the `CHANGELOG.md` section on every `v*` tag
* `rahla-developer` skill ships in-repo (`.claude/skills/rahla-developer/`); added `migration.md` (per-version migration reference 1.2.1 → 1.3.3)

### Dependency Updates

* Jedis: `7.5.2 > 7.5.3`
* Log4j2: `2.26.0 > 2.26.1`
* Base image: `linuxserver/baseimage-alpine` `3.23 > 3.24`

### Bug Fixes

* `init-rahla` startup warning: `RAHLA_DEPLOY_PATH` was removed in 1.3.0, not 1.3.5; fixed the `org.apachle.felix` typo in the hint text

# 1.3.3 (2026-06-10)

### Improvements

* Custom CA certificates: drop PEM/`.crt` files into `/config/certs`; the new `init-rahla-certs` s6 service imports them into the JVM truststore before Karaf starts (idempotent, alias derived from the certificate CN) — no hand-built JKS needed
* Container pins `org.ops4j.pax.url.mvn.localRepository` to `/config/.m2` (pre-created, owned by `abc`) so feature-install downloads use a fixed, persistent path instead of an ambiguous `~/.m2`; set in the `Dockerfile` only, so local non-container runs are unaffected
* Renovate: only minor/patch updates are PR'd (no major); the Temurin JRE version is monitored via a customManager (Dependency Dashboard, approval-gated); Siddhi (EOL) and `wagon-ssh-external` are ignored

### Dependency Updates

* JRE (Temurin): `jdk-21.0.10+7 > jdk-21.0.11+10`
* opentelemetry agent: `2.22.0 > 2.26.1`
* Apache Camel: `4.18.1 > 4.18.2` (held at 4.18.x — the Karaf `apache-camel` features the assembly needs are not published for 4.20.x)
* Groovy: `4.0.30 > 4.0.32`
* Jackson: `2.21.3 > 2.22.0`
* Log4j2: `2.25.4 > 2.26.0`
* pax-logging: `2.3.3 > 2.3.4`
* Woodstox stax2-api: `4.2.2 > 4.3.0`
* commons-collections4: `4.4 > 4.5.0`
* commons-configuration2: `2.13.0 > 2.15.1`
* TinkerPop/Gremlin: `3.7.3 > 3.8.1`
* Jedis: `7.5.0 > 7.5.2`
* OpenTelemetry SDK extension-autoconfigure: `1.61.0 > 1.63.0`
* Agrona (loki-appender): `1.12.0 > 1.23.1`
* Maven plugins: compiler `3.14.0 > 3.15.0`, resources `3.3.0 > 3.5.0`, deploy `3.1.0 > 3.1.4`, install `3.1.0 > 3.1.4`
* Not pulled: major updates (per Renovate policy); `janusgraph-driver` stays at `1.1.0` (the only newer version offered is a timestamped build, not a clean release)

### Bug Fixes

* `JedisServiceImpl`: the SSL-support change used `Dictionary.getOrDefault(...)`, which does not compile (method is on `Map`, not `Dictionary`); now uses the existing `boolProp()` helper — `main` did not build before this
* `Dockerfile`: `KARAF_SYSTEM_OPTS` still referenced `opentelemetry-javaagent-2.22.0.jar` while the assembly ships `2.26.1`, so the `-javaagent` path did not exist and the JVM failed to boot — synced to `2.26.1`

### Removed

* KAR-based offline packaging (`manifests/feature-kar.xml`). Offline images now prime Karaf's OSGi cache at build time (boot once → install → ship the cache) instead of resolving a KAR closure.

# 1.3.2 (2026-05-02)

### Bug Fixes

* `etc/org.ops4j.pax.url.mvn.cfg`: fixed empty repository entry that broke boot-feature resolution on Karaf 4.4.11. The bundled `pax-url-aether` parser strips the leading `+` flag from `org.ops4j.pax.url.mvn.repositories`; the previous ` +,` value left a stray comma, so the split produced an empty first entry which the (now stricter) `MavenRepositoryURL` constructor rejects with `Repository spec is empty string.` The value is now `+ ` (no comma), preserving the "include settings.xml profile repos" semantics.

### Dependency Updates

* karaf: `4.4.9 > 4.4.11`

# 1.3.1 (2026-04-29)

### Bug Fixes

* `JedisServiceImpl`: fixed broken default for `host` (was `"65536"` — copy-paste from `maxContentLength`) → `localhost`
* `JedisServiceImpl`: connect-retry loop no longer swallows `InterruptedException`; the interrupt flag is restored
* `GraphSourceImpl`: stopped leaking a `Cluster` instance built twice during activate
* `GraphSourceImpl`: `deactivate` no longer NPEs when activate failed before the cluster/client were created
* `GroovyBeanFactoryImpl`: `InputStream` is now closed via try-with-resources, replaced deprecated `new URL(String)` with `URI.create(...).toURL()`
* `OsgiRouteTemplateParameterSource`: malformed `camel.route.template.*` keys are skipped instead of throwing `StringIndexOutOfBoundsException`
* `TemplateFileInstaller`: fixed broken log messages (`BUG():`, `template{}`); YAML parser is now closed

### Improvements

* Public APIs (`GroovyBeanFactory`, `GraphSource`, `JedisSource`) and component impls now have Javadoc describing accepted URLs, factory PIDs and config keys
* Replaced raw types and string-concatenated log messages with parameterised logging
* `JedisSource` and `JedisServiceImpl` are marked `@Deprecated` (already EOL per runtime warning)

### Build / POM cleanup

* Parent `pom.xml`: removed duplicate plugin-version property block, dead properties (`java.version`, `javax.ws.rs-api.version`, `opentelemetry.version`, `org.osgi.service.jpa.version`, `org.osgi.util.function.version`) and dead `org.codehaus.groovy` `indy` entries (Groovy 4 ships under `org.apache.groovy` without `indy` classifier); regrouped properties by topic
* Parent `pom.xml`: `disruptor` dependency now uses `${disruptor.version}` instead of a hardcoded version
* `assembly/pom.xml`: removed duplicate `mvn:io.undertow/undertow-core/2.2.37.Final` entry from `<blacklistedBundles>`
* `rahla/pom.xml`: dropped ~150 lines of stale commented-out Groovy embedding configuration; consolidated `groovy-*` dependencies and normalised tag order

### Dependency Updates

* camel: `4.10.7 > 4.18.1`
* jackson2: `2.21.0 > 2.21.3`
* pax-logging: `2.3.2 > 2.3.3`
* lombok: `1.18.42 > 1.18.46`
* log4j2: `2.25.3 > 2.25.4`
* jedis: `7.2.1 > 7.5.0`
* log4j loki appender: `0.9.41 > 0.9.42`
* opentelemetry-sdk-extension-autoconfigure: `1.59.0 > 1.61.0`

# 1.3.0 (2026-02-12)

### Changes *BREAKING*
* Switched base iamge to `linuxserver/baseimage-alpine:3.23`
* Switched to temurin `jdk-21.0.10+7`
* **Breaking:** LSIO conventions 
  * moved rahla from `/rahla` to `/app/rahla`. 
  * `/app/rahla/deploy` is linked to `/config/deploy`.
  * `/app/rahla/etc` is linked to `/config/etc`.
  * `/rahla/deploy` is no longer scanned for files
* Added kubernetes deployments `manifests/rahla.yaml`
*  **Breaking:** RAHLA_DEPLOY_PATH has been removed; if you require this functionality use `org.apache.felix.fileinstall`
*  **Breaking:** replaced pax-web-http-jetty with pax-web-http-undertow
*  Replaced pax-logging-* from karaf with rahla-logging version

### Dependency Updates

* karaf: `4.4.8 > 4.4.9`
* groovy: `4.0.29 > 4.0.30`
* opentelemetry-sdk-extension-autoconfigure: `1.57.0 > 1.59.0`
* jackson2: `2.20.1 > 2.21.0`
* pax-logging: `2.3.1 > 2.3.2`
* log4j2: `2.25.2 > 2.25.3`
* log4j loki appender `0.9.32 > 0.9.41`
* redis.clients:jedis  `7.1.0 > 7.2.1`

# 1.2.4 (2025-09-19)

### Dependency Updates

* Switched base image from eclipse temurin to linuxserver/baseimage-debian:trixie
* karaf: 4.4.7 -> 4.4.8
* camel: 4.10.3 -> 4.10.7
* groovy: 4.0.25 -> 4.0.29
* jackson2: 2.18.2 -> 2.20.1
* pax-logging: 2.2.8 -> 2.3.1
* lombok: 1.18.36 -> 1.18.42
* commons-configuration2: 2.12.0 -> 2.13.0
* log4j2: 2.24.3 -> 2.25.2
* jedis: 5.2.0 -> 7.1.0
* opentelemetry_agent: 2.12.0 -> 2.22.0
* opentelemetry-sdk-extension-autoconfigure: 1.21.0-alpha -> 1.57.0

# 1.2.3 (2025-09-19)


### Fix 

* Fixed invalid useradd

# 1.2.2 (2025-09-19)


### Changes 

* Switched base image from eclipse-temurin:21-jre-alpine to eclipse-temurin:21-jre


# 1.2.1 (2025-07-15)


### Changes 

* Camel Osgi Route Templates have been moved into a separate feature `<feature>camel-route-templates</feature>`


# 1.2.0 (2025-05-20)


### Changes (A lot breaking)

* Camel feature was removed from preinstalled feature list, so add `<feature>camel</feature>` to your features.xml or install manually (Improves startup speed)
* SmartUrl was removed without replacement
* Jedis and Janusgraph sources have been moved into separate bundles and features `<feature>graphsource</feature>` `<feature>jedissource</feature>`
* Interfaces GraphSource and JedisSource have been moved from rahla.api to rahla.jedissource and rahla.graphsource. For referencing: `interface="rahla.graphsource.GraphSource"`
* Base docker image was bumped to java temurin 21 on alpine 3
* Updated to camel 4.10.3
* Updated janusgraph client to 1.1.0
* We recommmend to use /rahla/deploy instead of /deploy. Hence, RAHLA_DEPLOY_PATH env variable and ```org.apache.felix.fileinstall-rahla.cfg ```will be removed in a future release. You can add you own file install handler via deploy.
    ```
    felix.fileinstall.dir = ${env:RAHLA_DEPLOY_PATH:-/deploy/}
    felix.fileinstall.filter = .*
    felix.fileinstall.poll = 1000
    felix.fileinstall.start.level = 80
    felix.fileinstall.active.level = 80
    felix.fileinstall.log.level = 3
   ```
* Siddhi was set to deprecated due to inactivity of the project. If db crud is required we recommend migrating to camel-mybatis
* resource:deploy for Groovy bean Factory is set to deprecated. Groovy bean Factory now accepts URLs like file:// http://
* Camel resource:deploy in context is set to deprecated. Use resource:file: with fully qualified path or relative to /rahla instead

#### Tips

If you build your own container from rahla base image you can start and stop karaf during building the images. This preinstalls all features and keeps container start times very low.
```
FROM datatactics/rahla:latest
USER rahla
ADD deploy /rahla/deploy
RUN (sleep 60; karaf stop ) & karaf server
```
  
  

# 1.1.2 (2025-02-26)


### Bug Fix

* Added Capabilities to handle SpiFly handling for ServiceLoader


# 1.1.1 (2025-02-12)


### Changes

* Shaded Groovy Libs into Rahla bundle until groovy 4 is implemented as an fragment host

# 1.1.0 (2025-02-07)


### Changes

* Camel Version : 4.9.0
* Karf Version: 4.4.9
* Mulitiple dependency updates


# 1.0.21 (2024-XX-XX)


### Changes

* Added documentaiton
* Camel Version : 3.22.2
* Karf Version: 4.4.6
