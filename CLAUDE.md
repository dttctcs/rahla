# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this repo builds

Rahla is an Apache Karaf assembly (OSGi container) preconfigured for Apache Camel, packaged as a Docker image. The Maven reactor produces a Karaf distribution under `assembly/target/assembly/`, which the `Dockerfile` copies into `/app/rahla` of a `linuxserver/baseimage-alpine` image. Runtime convention is LSIO: `/app/rahla/etc` and `/app/rahla/deploy` are symlinks to `/config/etc` and `/config/deploy`, and the `org.apache.felix.fileinstall` bundle hot-loads anything dropped into `/config/deploy` (jars, `.cfg`, `.groovy`, Camel XML/YAML, route-template YAML). The `Dockerfile` also pins the pax-url maven repo to `/config/.m2` (`org.ops4j.pax.url.mvn.localRepository`, set there — **not** in the assembly's `org.ops4j.pax.url.mvn.cfg`, so local non-container runs are unaffected) and pre-creates it owned by `abc`: feature-install downloads then land at a deterministic, persistent path instead of an ambiguous `~/.m2` (under a numeric `USER`, `$HOME` is not read from passwd). This is what lets an offline image pre-seed `/config/.m2` at build time so the FeaturesService re-resolves `install="auto"` features offline without re-downloading.

## Dockerfile & base image (Renovate-automerged, nightly auto-release)

The `Dockerfile` has two digest-pinned images: `ghcr.io/linuxserver/baseimage-alpine:3.24@sha256:…`
(LSIO, the runtime base) and `eclipse-temurin:21.0.x_y-jre-alpine-3.24@sha256:…` as stage `jre`,
from which only `/opt/java/openjdk` is copied (`COPY --from=jre`). The `apk add` list is the runtime
deps from adoptium's `21/jre/alpine/3.24` Dockerfile (minus `gnupg`) — re-check it when moving to a
new alpine release. There is no wget/ESUM/gpg block any more; the digest pin is the integrity check.

`renovate.json` puts both images in one group (`renovate/base-images`, digest + minor/patch,
**automerge** once `build.yaml` is green on the branch — non-main branches build but never push). `automergeType: branch`: Renovate pushes its signed commit straight to `main` / `release/1.3` (bot account `datatactics` is on the push whitelist), because PR merges need an approval the bot never gets.
Temurin uses a `regex:` versioning that parses `21.0.13_9` / respins `21.0.12.1_1` and keeps the
`-jre-alpine-3.24` suffix fixed; the LSIO tag only follows its digest. **Moving to alpine 3.25 is
manual and must change both `FROM` lines together** (musl JRE must match the base).

`.forgejo/workflows/release.yaml` also runs nightly (`schedule`, 02:30 UTC): its gate step releases a
patch **only if every non-merge commit since the last `v*` tag (ignoring `[maven-release-plugin]`)
is authored by `renovate-bot@datatactics.de`**, and writes the `### Dependency Updates` bullets into
the unreleased CHANGELOG section itself. Any human commit on `main` → nightly skips (warning in the
run log) and the release goes through the button as before. Maven Renovate PRs are **not**
automerged — they are triaged by hand weekly (tests); once merged they ride the next nightly release.

**Two maintained release lines.** `main` = 1.4.x (Karaf 4.5), `release/1.3` = 1.3.x (Karaf 4.4, branched
from the 1.3.14-SNAPSHOT state after v1.3.13). Renovate targets both (`baseBranchPatterns`; with >1 base
branch its branches are `renovate/main-…` / `renovate/release/1.3-…`), with `matchBaseBranches` caps on
`release/1.3`: Karaf `<4.5`, Camel `4.18.x`. The nightly run is a matrix over both branches (a
`schedule` only fires from the default branch) — the gate runs per branch against that branch's last tag
(`git describe`), commits go to that branch via the API. The button releases the branch it is started on.
**Keep `.forgejo/workflows/*.yaml` and `renovate.json` identical on both branches** (Renovate reads its
config from `main` only; workflows run from the branch's own copy). `build.yaml` sets `latest` only for
`main` and for tags reachable from `origin/main`; every tag also gets `<major>.<minor>`. Dependency-Track has one project per line (`oss/rahla-1.4`, `oss/rahla-1.3`; the old `oss/rahla` holds the history up to 1.4.0). Fixes for both
lines: commit on `main`, cherry-pick to `release/1.3` (own CHANGELOG section `# 1.3.x (unreleased)`).
`release/1.3` needs the same branch protection as `main` (signed commits, `RELEASE_TOKEN` owner on the
push whitelist, Renovate allowed to merge).

Images are signed in `build.yaml` with cosign (key-based — public Fulcio does not trust Forgejo as
OIDC issuer): secrets `COSIGN_PRIVATE_KEY` + `COSIGN_PASSWORD`, public key `cosign.pub` in the repo
root (`cosign.key` is gitignored and must never be committed). `build-push-action` also attaches
`provenance: mode=max` and `sbom: true`.

Also manually coupled: `KARAF_SYSTEM_OPTS` hardcodes the **agent jar filenames+versions**
(`jmx_prometheus_javaagent-*.jar`, `opentelemetry-javaagent-*.jar`, `jolokia-agent-jvm-*-javaagent.jar`). These must match the versions
the assembly actually ships (the parent `pom.xml`) — bump them together, or the `-javaagent:` path
won't exist at runtime.

## Build commands

JDK 21 is required (matches the CI workflow and `maven-compiler-plugin` source/target). Only the `rahla` module has unit tests (JUnit 5 via surefire, run automatically in `package`; `mvn -pl rahla test` runs just those). The standard build is `package`:

```sh
mvn --batch-mode --update-snapshots clean package
```

A successful build produces `assembly/target/assembly/` (the Karaf distribution) which the Docker build consumes:

```sh
docker build -t datatactics/rahla:dev .
```

Build a single module against already-installed siblings, e.g. just the `rahla` bundle:

```sh
mvn -pl rahla -am package
```

Releases use `maven-release-plugin` (the recent commits `[maven-release-plugin] prepare release/next iteration` show the convention); tags are then picked up by `.forgejo/workflows/build.yaml` (Forgejo Actions — GitHub ignores `.forgejo/`) to publish `docker.io/datatactics/rahla`. The version bump itself runs either locally (`mvn release:prepare`) or from the Forgejo UI via `.forgejo/workflows/release.yaml` — a `workflow_dispatch` workflow (inputs: release version, next dev version, dry run) that does nothing but `release:prepare`. It needs the secret **`RELEASE_TOKEN`** (a PAT with `write:repository`, optionally paired with the variable `RELEASE_USER`): Forgejo never triggers a workflow from a push authored with the built-in token, so a tag pushed with that token would land but leave `build.yaml` unrun. `main` requires signed commits and Forgejo signs only what it commits itself (instance key, `CRUD_ACTIONS = always` in `dtacs-k8s` `forgejo/forgejo/patch-signing.yaml`), so the workflow runs `release:prepare -DpushChanges=false` and replays its local commits through `POST …/contents`; only the tag is pushed with git. The owner of `RELEASE_TOKEN` must therefore be on the **push whitelist** of `main`'s branch protection. A local `mvn release:prepare` pushes directly and only works with a signing key Forgejo knows. `-Dtag=v${version}` is passed explicitly because the pom sets no `<tagNameFormat>` and the plugin default would produce `reactor-X.Y.Z`. Only `release:prepare` runs, never `release:perform` — there is no `<distributionManagement>`. Two release objects are created from the same `CHANGELOG.md` section, by two separate workflows — **Forgejo never runs anything under `.github/`**, because it ignores that directory entirely as long as `.forgejo/` exists (so the `github.server_url` guard in `release.yaml` is belt-and-braces, not the mechanism):

- **Forgejo** (`repo.datatactics.dev`): job `forgejo-release` in `.forgejo/workflows/build.yaml`, tag-gated, `POST /api/v1/repos/${{ github.repository }}/releases` with `${{ github.token }}` (HTTP 409 = release already exists, treated as success so re-runs are safe).
- **GitHub mirror** (<https://github.com/dttctcs/rahla>): `.github/workflows/release.yaml` — no build runs there; the release exists so Renovate consumers can track rahla via the `github-releases` datasource.

Keep the two changelog-extraction `awk` snippets in sync when you touch either. All dependencies come from Maven Central — there is no extra repository (the `dtacs` repo for the patched Siddhi artifacts went with Fradi in 1.3.6).

**On every version bump (incl. Renovate updates), hand-update the version strings that are NOT derived from the pom:** the `README.md` lines `Current release ships **Karaf … + Camel …**` and `Rahla x.y.z ships **Camel …**`, and add a `CHANGELOG.md` entry. On a **Karaf** bump also update the hardcoded `version=4.5.x` entries in `assembly/src/main/resources/assembly/etc/custom.properties` (copied from Karaf's own `config.properties`) and check that `pax-logging.version` still matches the pax-logging that Karaf's `startup.properties` ships — otherwise the assembly starts two pax-logging versions. Also keep **`camel.version` capped at the latest published `org.apache.camel.karaf:apache-camel` features release** — `assembly/pom.xml` pulls the Karaf `apache-camel` features descriptor by `${camel.version}` (no explicit version), and the Karaf distribution lags camel-core, so don't take Renovate's camel-core version blindly (e.g. use `4.18.2`, not `4.20.0`). Always `mvn package` after a Camel bump. `renovate.json` enforces this automatically for bot PRs: updates for `org.apache.camel:*` (base camel) are disabled so the shared `${camel.version}` property tracks only `org.apache.camel.karaf` — a "missing" camel PR is intentional; the cap rule above still applies to manual bumps. It also sets `dependencyDashboard: true` (the global self-hosted config disables the dashboard; it is the overview of pending and rate-limited updates).

## Running locally (without Docker)

After `mvn package`, the Karaf assembly under `assembly/target/assembly/` is directly runnable — useful for reproducing OSGi wiring problems without the container layer. The `bin/` scripts mirror Karaf's standard set: `karaf` (foreground), `karaf debug` (foreground + JDWP on `5005`), `start` (daemon), `stop`, `status`, `client` (SSH client to the running instance).

```sh
# foreground with debug agent
assembly/target/assembly/bin/karaf debug

# or as a background daemon
assembly/target/assembly/bin/start
assembly/target/assembly/bin/client    # admin / admin (users.properties defines only `admin`, password `${env:ADMIN_PASS:-admin}`)
assembly/target/assembly/bin/stop
```

Logs land in `assembly/target/assembly/data/log/karaf.log`. Note this layout differs from the container, where `etc/` and `deploy/` are symlinked to `/config/...` — locally they're just `assembly/target/assembly/etc/` and `.../deploy/`.

## Reactor layout (what each module is)

The root `pom.xml` is `<packaging>pom</packaging>` and lists modules in `<modules>`. Each bundle module has a sibling `features/<name>` module that emits a Karaf feature XML referencing it.

- **`rahla/`** — main OSGi bundle. Groovy 4 is **not** embedded any more (that was the shaded-jar era; its leftover `META-INF/groovy/*` and Groovy `META-INF/services/*` descriptors were removed in 1.3.6) — the `groovy-*` jars ship as separate bundles via the `features/rahla` feature, Karaf's stock Groovy is blacklisted in the assembly, and the rahla bundle reaches them through `DynamicImport-Package: *`. Provides `rahla.api.GroovyBeanFactory` (**deprecated since 1.3.6**, `log.warn` on every `createBean`: compiles a Groovy class from any URL into a bean, in-memory, one shared `GroovyClassLoader`) and `rahla.groovy.GroovyBundleDeployer` (1.3.6: fileinstall `ArtifactUrlTransformer` + `rahla-groovy:` URL handler that turns every `*.groovy` in deploy into a bundle `rahla.groovy.<file>`; the pure compile-to-jar step is `GroovyBundleBuilder`, covered by unit tests). Also contributes a Karaf shell command (`log:logs`, see `rahla/commands/ShowCommand.java`).
- **`camel-osgi-route-templates/`** — implements `org.apache.felix.fileinstall.ArtifactInstaller` to translate route-template YAML files dropped in `/config/deploy` into `camel.route.template` factory configurations (see `TemplateFileInstaller.java`). YAML schema: `templateId`, `sharedConfigPid` (optional), `routes[].id`, `routes[].parameters` (a flat map of template parameters).
- **`features/<name>/`** — Karaf feature XML modules (`<packaging>feature</packaging>`). The `features/rahla` feature carries no HTTP server (the Undertow pin went in 1.3.5, pax-web itself in 1.3.13). The `features/logging` feature is `rahla-logging` and replaces Karaf's stock pax-logging bundles.
- **`assembly/`** — `<packaging>karaf-assembly</packaging>`; produces the Karaf distro. This is where Rahla's runtime profile is decided, and several things deserve attention before changing dependencies:
  - **`<startupFeatures>`**: `rahla-logging` (so Rahla's pax-logging replacements load before anything else), `wrap`.
  - **`<bootFeatures>`**: `standard`, `scr`, `spifly`, `rahla` — note Camel is NOT preinstalled (1.2.0 change) and **no pax-web / servlet container is booted** (1.3.13 change; 1.3.0–1.3.12 booted `pax-web-http-undertow` + the `jolokia` feature). Jolokia is a JVM agent now (`<library>` `org.jolokia:jolokia-agent-jvm:${jolokia.version}` classifier `javaagent`, port 8181, `authMode=jaas,realm=karaf`). Don't put `pax-web-*` back into boot: pax-web 8 is javax (Undertow 2.2 / Jetty 9.4 / Tomcat 9) and clashes with Camel 4's jakarta servers.
  - **`<installedFeatures>`**: `camel-route-templates` — present in the kar but not auto-started.
  - **`<blacklistedBundles>`** (also written to `etc/org.apache.karaf.features.xml`, so it applies to runtime feature installs too): version **ranges** that leave exactly Rahla's own Jackson (`${jackson2.version}`; annotations `2.22`), woodstox-core (7.2.0), stax2-api (`${stax2-api.version}`) and Groovy (`${groovy.version}`) installable — Karaf's specs `jackson` feature, pax-web and camel-karaf otherwise start their own copies next to Rahla's. After a Karaf/Camel/Jackson bump, check `bundle:list | grep -i jackson` shows one version.
  - **`<featuresProcessing>`** → `assembly/src/main/filtered-resources/features-processing.xml`: `<bundleReplacements>` lifting every Jetty 12.1 bundle of camel-karaf's `camel-jetty` to `${jetty.version}` (parent pom; a `dependencyManagement` entry exists only so Renovate sees the property). The plugin merges the blacklist into this file → `etc/org.apache.karaf.features.xml`. After a Camel bump check `bundle:list -l | grep jetty` shows only `${jetty.version}` and that camel-karaf did not add Jetty artifacts missing from the list (since Karaf 4.5 also `jetty-client`, `jetty-xml`, `jetty-ee-webapp`, which come from Karaf's own Jetty). REST default is `camel-jetty`; `camel-undertow` is opt-in for users.
  - `<javase>21</javase>` is the OSGi execution-environment header for the assembly (karaf-maven-plugin 4.5 rejects 17).
  - Karaf 4.5 dropped the `spring-legacy` features repo; it is no longer referenced.

## OSGi runtime conventions

- Components use OSGi DS annotations (`@Component`, `@Activate`, `@Reference`) — no Blueprint inside Rahla's own code. The `karaf-services-maven-plugin`'s `service-metadata-generate` goal runs in `process-classes` to emit DS XML.
- Configuration-driven services use `configurationPid = "rahla.<name>"` with `ConfigurationPolicy.REQUIRE`, so they instantiate per `.cfg` file dropped in `/config/deploy` (felix.fileinstall picks them up).
- User-deployed Camel contexts are XML/YAML files in `/config/deploy` and reference services via `<reference interface="..." filter="..."/>`. The README has working examples for Groovy beans; `examples/` holds runnable deploy directories (local Groovy-bundle demo, Redis, JanusGraph).
- Lombok is used widely (`@Log4j2`, etc.); `maven.compiler.proc=full` is set in the parent POM so annotation processors run.

## Deprecated / removed (stay out unless intentionally restoring)

- `RAHLA_DEPLOY_PATH` env var — gone; use `org.apache.felix.fileinstall-*.cfg` instead.
- `/rahla/deploy` and `/deploy` paths — only `/config/deploy` is monitored; the s6 init script under `root/etc/s6-overlay/s6-rc.d/init-rahla/run` warns on the legacy paths.
- `resource:file:` URL prefix in `GroovyBeanFactoryImpl` — deprecated; new code should pass real URLs (`file://`, `http://`).
- The Fradi/Siddhi CEP component (`fradi/`, `features/fradi`, `*.siddhi` in `/config/deploy`) — removed in 1.3.6 after being EOL since 1.2.0. Use `camel-mybatis`, `camel-stream` or another supported Camel component.
- `jedissource` (`rahla.jedissource.JedisSource`, factory PID `rahla.jedissource`) and `graphsource` (`rahla.graphsource.GraphSource`, factory PID `rahla.graphsource`) — removed in 1.3.6. Replacements are recipes, not bundles: `examples/redis/` and `examples/janusgraph/` (features.xml + Groovy bean + `.cfg`), see `migration.md` 1.3.6.
- The `loki-appender` (Grafana Loki Log4j2 appender, `<Loki/>` in `log4j2.xml`, `rahla.log.loki.*` properties) — removed in 1.3.6 after being deprecated in 1.3.5. Ship logs with the OpenTelemetry logs exporter (`OTEL_LOGS_EXPORTER`) or let the platform scrape the JSON console log.
