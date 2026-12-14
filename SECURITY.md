# Security Policy

## Reporting a vulnerability

Please **do not** open a public GitHub issue for a security problem.

**This fork has its own reporting channel, and the ASF one no longer applies to it.**
The ASF terminated the MetaModel project by board resolution on 16 June 2021 and moved
it to the Attic; `dev@metamodel.apache.org` and the ASF vulnerability process served
that project and no longer serve this fork. Report a vulnerability here through
**GitHub Security Advisories** on this repository, or by contacting the maintainers
directly.

Include: the affected module and version, a description of the issue, the
input that triggers it, and the impact. Please do not include exploit code in
public channels.

## What was fixed here, and what the world knows about it

The 64 defects in `docs/DEFECT-REGISTER.md` are fixed in this fork. **None of them was
ever assigned a CVE or a GHSA**, because the ASF retired the project in June 2021 — before
any advisory was issued — and the archive it left behind is empty: MITRE NVD returns zero
results for the project, the GitHub Advisory Database returns an empty list for every
MetaModel artefact, and the ASF's own project advisories page has no MetaModel entry at all.

That has two consequences worth stating plainly:

* **The fork is ahead of the advisory record, not behind it.** There is no advisory ID to
  point a consumer at, so a consumer cannot check for a CVE to decide whether they need
  this fork. The S1 identifier injection in the JDBC layer, the XXE exposures in the file
  and SOAP adapters, and the unrestricted deserialisation were real, and they were
  invisible to every database that tracks vulnerabilities.
* **The fixes have never been announced to anyone.** The people still running 5.3.3 do not
  know. That is a disclosure problem, not a publishing one, and it is the reason the
  Attic page asks a fork to say so.

## Supported versions

MetaModel is a library, not a hosted service. Fixes land on `master` and are
released in the next minor version. Security fixes are backported only to the
most recent release.

## Threat model — what a MetaModel user should be aware of

MetaModel reads data from datastores and runs queries against them. Its
security boundary is therefore **the data and the metadata it is pointed at**,
not a network perimeter.

### 1. Untrusted files

The file-based adapters — `csv`, `excel`, `json`, `xml`, `arff`, `fixedwidth`,
`openoffice` — parse files that a user may have received from an untrusted
source. Treat them as hostile input:

- **XML (`xml` module)** — the parser must reject DTDs and external entities.
  External entity resolution in the XML adapters is a remote file disclosure and
  SSRF primitive. See the XXE entries in `docs/DEFECT-REGISTER.md`.
- **Excel (`excel` module)** — `.xlsx` and `.ods` files are ZIP archives. They
  must be read with the archive expansion bounded, and the XML parts inside
  them are subject to the same XML rules.
- **CSV (`csv` module)** — CSV values beginning with `=`, `+`, `-` or `@` are
  interpreted as formulas by spreadsheet applications. If you write CSV that
  will be opened in a spreadsheet, quote or prefix such values.
- **POJO (`pojo` module)** — the POJO adapter instantiates classes
  reflectively. Only point it at classes you control.

### 2. Untrusted identifiers

MetaModel's JDBC adapter renders schema, table and column names into SQL
text. Identifier names must be quoted, and embedded quote characters escaped
by doubling them. If you build a `DataContext` from metadata that came from an
untrusted source, untrusted identifiers will reach the database.

### 3. Deserialization

`org.apache.metamodel.util.LegacyDeserializationObjectInputStream` exists to
read legacy MetaModel objects. Java deserialization is dangerous on untrusted
input; the class therefore applies a class allow-list. Do not deserialize a
stream you did not produce.

### 4. Credentials

Connection strings, passwords and tokens may appear in datastore
configuration. They must never be written to logs. If you configure a
datastore with credentials, keep them out of source control and out of any
log aggregation pipeline.

### 5. Network adapters

The `couchdb`, `mongodb`, `elasticsearch`, `hbase`, `cassandra`, `dynamodb`,
`kafka`, `hadoop`, `neo4j`, `salesforce` and `sugarcrm` adapters connect to
remote services. Use TLS, and prefer client libraries that verify certificates
and hostnames. Endpoint URLs supplied by configuration are fetched by the
library — do not derive them from untrusted input.

### 6. AI agents

MetaModel is a library and cannot decide which tables an AI agent may read,
whether it may write, or what a row limit should be. If an agent is to reach a
datastore through MetaModel, put a **policy proxy** between them and expose
the proxy through an **MCP server** — the proxy holds the credentials and
enforces the policy; the MCP server only translates tools. See
`docs/AGENT-ACCESS.md`, which also records what `apache/metamodel-membrane`
contributes and why its 2019 implementation must not be deployed as it stands.
