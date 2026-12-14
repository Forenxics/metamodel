# AGENTS.md

Apache MetaModel — a Java data-access framework that exposes one unified query API over many
datastores (JDBC, CSV, Excel, JSON, XML, ARFF, fixed-width, POJO, OpenOffice, MongoDB,
CouchDB, Elasticsearch, Cassandra, HBase, DynamoDB, Kafka, Hadoop, Neo4j, Salesforce,
SugarCRM). 30 Maven modules.

## Setup commands

- **Published bytecode floor: Java 8.** The library is compiled with
  `maven.compiler.release=8`, so it runs on a Java 8 runtime. Do not raise the floor
  without an explicit product decision — it breaks every consumer on older Java.
- **JDK used to run the build: 11, 17, 21 or 25.** The *test* toolchain needs Java 11
  or later (EasyMock 5 requires it), so JDK 8 cannot run the build at all.
- Two launchers sit one directory above the repo root, and both pin `JAVA_HOME`:
  - `mvnw.cmd` — Temurin **21.0.12** (the default)
  - `mvnw25.cmd` — Temurin **25.0.4.1+1** (the current LTS)
- Maven: **3.9.9**, vendored at `.tools/apache-maven-3.9.9`.
- Install deps: `& 'E:\MINIMAX\metamodel-master\mvnw.cmd' -B clean install`

## Build & test commands

```powershell
cd 'E:\MINIMAX\metamodel-master\metamodel-master'

# full reactor
& 'E:\MINIMAX\metamodel-master\mvnw.cmd' -B clean install

# one module (fast loop — deps are already installed in ~/.m2)
& 'E:\MINIMAX\metamodel-master\mvnw.cmd' -B -pl <module> test

# one module plus its reactor dependencies
& 'E:\MINIMAX\metamodel-master\mvnw.cmd' -B -pl <module> -am test

# one test class
& 'E:\MINIMAX\metamodel-master\mvnw.cmd' -B -pl <module> test '-Dtest=SomeTest'
```

> **PowerShell**: always quote `-D...` arguments (`'-Dmaven.test.failure.ignore=true'`).
> Unquoted, PowerShell mangles them into a bogus lifecycle phase.

## Project layout

- `core/` — the engine: query model, schema model, update builders, utilities. Everything depends on it.
  - `core/.../query/` — query clauses, filters, aggregates, SQL rendering
  - `core/.../schema/` — table/column/relationship model (mutable + immutable variants)
  - `core/.../data/` — rows and data sets
  - `core/.../util/` — comparators, refs, resources, date helpers
  - `core/.../factory/` — `DataContext` discovery and instantiation
- `<adapter>/` — one directory per datastore: `jdbc`, `csv`, `excel`, `json`, `xml`, `arff`,
  `fixedwidth`, `pojo`, `openoffice`, `couchdb`, `mongodb` (+`mongo2`/`mongo3`), `elasticsearch`
  (+`common`/`native`/`rest`), `hbase`, `cassandra`, `dynamodb`, `kafka`, `hadoop`, `neo4j`,
  `salesforce`, `sugarcrm`, `spring`, `full` (aggregate artifact).
- `docs/` — long-form documentation, including the audit brief and defect register.

## Architecture in one paragraph

A `DataContext` exposes tables and executes queries. `Query` is a six-clause model (select,
from, where, group by, having, order by) built through `QueryPostprocessDataContext` and
`QueryPostprocessDelegate`. Filters are `FilterItem` trees evaluated either in memory by
`FilterItem.evaluate(Row)` or translated to a datastore-native query by an
`AbstractQueryRewriter` (one per dialect). `UpdateableDataContext` handles writes through
`InsertBuilder` / `UpdateBuilder` / `DeleteBuilder` / `CreateTableBuilder` / `DropTableBuilder`.
Adapters implement `DataContext`, `DataSet` and the builders; the `intercept/` package lets
callers post-process or filter results.

**Where to change what:** query semantics → `core/query`; SQL generation for one database →
`jdbc/dialects/`; a new datastore → copy the shape of an existing adapter module; schema model
changes ripple into every adapter, so treat them as public API.

## Code style

- 4-space indent, no tabs in Java files (POM files use tabs).
- Apache license header on **every** new `.java` file — the build runs `apache-rat` and fails without it.
  Copy it verbatim from a neighbouring file in the same module. `.md` files are exempt.
- Line width ~120 is the norm but not enforced; do not reformat untouched lines.
- Public API is a compatibility promise — this is a widely used Apache library. Never change
  a public signature or observable behaviour without saying so explicitly in your report.

## Testing instructions

- Unit tests: `& 'E:\MINIMAX\metamodel-master\mvnw.cmd' -B -pl <module> test` (JUnit 4, some
  legacy JUnit 3 `TestCase` classes still exist).
- Integration tests live in `src/test/java/**/integrationtests/` and need live databases or
  Docker. They are skipped by default; enable them with the `integration-test` profile and a
  `metamodel-integrationtest-configuration.properties` in your home directory.
- **Every fix needs a regression test that fails before the fix and passes after it.** Prove it:
  revert the production change, confirm the test fails for the stated reason, then re-apply.
  A green suite and a *proving* suite are different claims.
- Never weaken, disable or delete an existing test to make the build pass.

## Security

- This library parses untrusted files and builds SQL. Treat parsing (XML, CSV, XLSX, JSON) and
  SQL construction as untrusted-input boundaries.
- Never log credentials, tokens, connection URIs or authorization headers.
- XML parsing must disable DOCTYPE and external entity resolution (CWE-611).
- Identifiers (schema/table/column names) rendered into SQL must be quoted **and** have
  embedded quote characters escaped by doubling them.
- `ObjectInputStream` subclasses must not deserialize untrusted input without a class allow-list.
- Never commit secrets.

## Known landmines

- **JDK-internal reflection.** `core/.../util/LegacyDeserializationObjectInputStream.java` used
  to reflect into `java.io.ObjectStreamClass` private members. Since Java 9 (JEP 403) that
  throws `InaccessibleObjectException`, and the class silently degraded. Use the public
  `ObjectStreamClass` API only — `getSerialVersionUID()` and `getFields()` are enough to
  recognise an enum descriptor (`suid == 0 && fields.length == 0`).
- **The SecurityManager is gone.** JDK 24 removed it permanently (JEP 486), and even
  `-Djava.security.manager=allow` now makes the JVM refuse to start. The Elasticsearch
  7.x test framework installs one, so the test JVM is given
  `-Dtests.security.manager=false` (the framework's own switch) instead.
- **EasyMock bundles its own ByteBuddy.** The EasyMock version decides which JDKs the
  class-mocking tests can run on — 5.2.0 could not generate classes on JDK 25. Bump
  EasyMock before bumping the JDK.
- **`maven.compiler.release`, not source/target.** With `source`/`target` only, code can
  call a Java 9+ API and still compile on a modern JDK, producing a class file that
  throws `NoSuchMethodError` on a real Java 8 runtime. `release` compiles against the
  Java 8 API signatures and makes that class of bug impossible.
- **Java 8 source level.** No `List.of`/`Map.of`, no `var`, no `Files.readString`, no
  `Optional.isEmpty`, no text blocks, no `Stream.toList()`.
- **A cloned query must stay bound to its own `FromItem`s.** `Query#clone()` clones the
  WHERE / GROUP BY / HAVING / ORDER BY items *with* the cloned query, so their
  `SelectItem`s point at the cloned `FromItem`s rather than at detached copies. The
  JDBC module depends on this: it quotes (and escapes) the alias of a `FromItem` *after*
  cloning the query, and every clause that qualifies a column with that alias has to
  see the quoted form. A clause cloned without the query renders its qualifier from a
  detached copy — unquoted and unescaped — which is both invalid SQL and a SQL
  injection. When you add a new clause type, clone it the same way.
- **Do not run `mvn install` concurrently** from more than one process — it races on `~/.m2`.
- **Maven Central cannot serve every legacy coordinate.** Some 2018-era JAX-WS artifacts only
  ever existed on now-dead plain-HTTP repositories; they are pinned in the POMs.
- **`sugarcrm`, `neo4j`, `full` and `spring`** are at the end of the reactor and depend on the
  JAX-WS code generation plugin; a failure there blocks the tail of the build.
- **`secrets` is not available in a step-level `if:` condition.** GitHub rejects the whole
  workflow before a job starts, and reports it as a *workflow file error* rather than as a
  mistake in the expression — so the symptom is a run that fails in 0 s with no jobs, and no
  log to read. Bind the secret at the **job** level (`env:`) and test the `env` context in the
  step (`if: env.SOME_KEY != ''`); `env` *is* available in a step-level `if:`.
- **A file that upstream tracks can still be dropped by `git add`.** `jdbc/src/test/resources/.gitignore`
  ignores `/trac.db`, but upstream committed it *before* that rule existed, so it is tracked
  there. Rebuilding a baseline with `git add -A` from a working tree silently drops it, and a
  fresh clone then fails `SqliteTest`. Compare the tree of a rebuilt baseline against upstream's
  with `git diff --stat <upstream> <baseline>` — comparing the *working tree* is not enough.
- **The `full` package duplicates some classes on purpose.**
  `full/tattletale-filters.properties` lists them — multi-release `module-info.class`,
  empty `package-info` markers, and the `javax.*` classes that the `jakarta.*`-named
  artifacts ship under the old namespace. Tattletale fails the build on any duplicate
  class that is *not* listed there, so regenerate that file when the dependency graph
  changes.

## Per-module runtime floors

The library's bytecode is Java 8, and **every module of it runs on Java 8** — including the
Elasticsearch ones. That was not true when this table was first written: it recorded
`org.elasticsearch:elasticsearch:7.17.28` as Java 11 bytecode and put the Elasticsearch
modules on Java 11. The jar was measured again class by class and the base of it is
**7,212 classes at major 52** (Java 8), with a single class at major 55 under
`META-INF/versions/11` — a multi-release overlay that is served only on Java 11 and
later, over a Java 8 base class. See `docs/SUPPLY-CHAIN.md` §5.6.

| Module | Needs | Why |
|---|---|---|
| every module, Elasticsearch included | **Java 8** | — |
| the **test** toolchain | **Java 11** | EasyMock 5.x, and the Elasticsearch test framework |

## The release branch, and the coordinates

`master` carries the upstream lineage and stays legible as a diff against it.
The **release branch `release/5.3.4-forenxics.1`** carries the Maven
coordinates of the publication:

| | `master` | `release/5.3.4-forenxics.1` |
|---|---|---|
| groupId | `org.apache.metamodel` | `com.forenxics.metamodel` |
| artifactId | `MetaModel-core` | `metamodel-core` |
| version | `5.3.4-SNAPSHOT` | `5.3.4-forenxics.1` |
| Java packages | `org.apache.metamodel.*` | `org.apache.metamodel.*` — **unchanged** |

Two of those are forced and one is deliberate:

- The **groupId** had to change, because the ASF owns `org.apache.metamodel`
  and the fork is not the ASF's to publish.
- The **artifactIds** had to be lowercased, because Maven Central rejects an
  artifactId with uppercase letters.
- The **Java packages deliberately did not change**, against the usual advice
  to rename them with the groupId. The serialised compatibility fixtures
  (`core/src/test/resources/*.ser`) embed the class names of the objects they
  hold, so a renamed package would make this library unable to read the
  objects that older MetaModel versions wrote — the rename would destroy the
  very backward compatibility the fixtures exist to prove. The Java packages
  also keep the fork a drop-in replacement.

The consequence is that a consumer could end up with **both** the ASF's
`org.apache.metamodel:MetaModel-core` and the fork's
`com.forenxics.metamodel:metamodel-core` on one classpath, and the older
classes might win. The fix for that is a coordinate change, and the fork's
consumers have a test that catches it — `MetaModelVersionTest` reads the
version of the MetaModel that actually won the classpath and fails when it is
older than 5.3.4.

## PR & commit conventions

- Branch from `master`; never push to it directly.
- Commit messages: `fix:` / `feat:` / `docs:` / `refactor:` / `chore:` / `test:`.
- Keep the build green: `mvn clean install` must pass end to end before opening a PR.
