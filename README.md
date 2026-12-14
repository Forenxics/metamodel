> **This is an unofficial fork.**
>
> Apache MetaModel was retired by the Apache Software Foundation in **June 2021**
> and moved to [the Attic](https://attic.apache.org/projects/metamodel.html) in
> July 2021. The ASF does not release retired projects, so this repository
> carries the fixes and the modernisation on top of the last upstream commit -
> they will never be released by the ASF.
>
> This fork is **not** an ASF project and is not endorsed by the ASF. It is
> maintained independently, and it exists so that the security fixes below are
> actually usable.
>
> What was found and changed:
>
> - [`docs/DEFECT-REGISTER.md`](docs/DEFECT-REGISTER.md) - 64 defects, with
>   the evidence for each, and the two findings that were **refuted** on
>   re-verification.
> - [`docs/AUDIT-BRIEF.md`](docs/AUDIT-BRIEF.md) - the rules the work was
>   done under.
> - [`SECURITY.md`](SECURITY.md) - the threat model.
> - [`AGENTS.md`](AGENTS.md) - notes for agents working in this repository.
>
> **Where this library is used.** The determination in
> [`docs/AGENT-ACCESS.md`](docs/AGENT-ACCESS.md) - what has to be true before
> an AI agent may reach a datastore through MetaModel - is implemented as
> [`Forenxics/metamodel-broker`](https://github.com/Forenxics/metamodel-broker),
> a policy-enforced data-access service with an MCP surface and a REST surface.
> It is the reason the security fixes here are worth having: a service that puts
> a policy layer between an agent and the database must not be running an
> unfixed library underneath it.
>
> The most serious fix is an **S1 SQL injection** in the JDBC layer: a FROM
> item alias was rendered unquoted and unescaped in the WHERE, GROUP BY, HAVING
> and ORDER BY clauses, while the FROM clause rendered it escaped. An alias
> containing a quote character could therefore terminate the identifier and the
> remainder of it became SQL. It is fixed at the root, in
> `org.apache.metamodel.query.Query#clone()`.
>
> The build was restored and modernised as well: it did not build at all when
> the audit started, and it is now green on **Temurin 21 and 25** with 1118
> tests and no failures, against live MongoDB, Cassandra, CouchDB and Neo4j.
>
> **The MongoDB adapter can now be opened by name.** It had a data context and
> a way to build one - the static `createMongoDbDataContext` of the `full`
> module, and a Spring delegate around it - but no `DataContextFactory`, which
> is the interface the registry loads. A data context with no factory cannot be
> opened by name, so MongoDB was reachable only by constructing it in code.
> There is a `MongoDbDataContextFactory` now, registered under the type
> `mongodb`, so `type=mongodb` opens a MongoDB the way `type=couchdb` opens a
> CouchDB. The collections of the database are discovered when they are not
> declared, and the context owns the client it opens.
>
> The ASF asks forks of Attic projects to let them know so that they can link
> to them - see the note on the
> [MetaModel page in the Attic](https://attic.apache.org/projects/metamodel.html).
>
> **Publishing.** The version in this repository is still `5.3.4-SNAPSHOT`,
> because that is what the upstream line was called and the ASF never released
> it. When the fork is published to Maven Central, it will be published under
> a group of its own - not `org.apache.metamodel`, which the ASF owns - and
> under the version **`5.3.4-forenxics.1`**. The qualifier is what makes the
> version say what it is: a fork of the 5.3.4 line, carrying the security
> fixes, and not a 5.3.4 that the ASF released.

## Apache MetaModel

MetaModel is a data access framework, providing a common interface for exploration and querying of different types of datastores.

<div>
<img src="http://metamodel.apache.org/img/logo.png" style="float: right; margin-left: 20px;" alt="MetaModel logo" />
</div>

### Mailing lists

The mailing lists below are the **upstream project's**, and the project was
terminated on 16 June 2021 — the lists are closed and the addresses no longer
reach anyone. Issues are taken on this repository, and a security problem is
reported privately as [SECURITY.md](SECURITY.md) says.

 * Developer list:  dev@metamodel.apache.org (closed)
 * User list:  user@metamodel.apache.org (closed)
 * Commits list:    commits@metamodel.apache.org (closed)

### Website

http://metamodel.apache.org/ (archived; the site is not maintained either)

### Documentation

Please check out our [wiki for user documentation](https://cwiki.apache.org/confluence/display/METAMODEL).

### Building the code

MetaModel uses maven as it's build tool. Code can be built with:

```
mvn clean install
```

### Running the integration tests

 1. Copy the file 'example-metamodel-integrationtest-configuration.properties' to your user home.
 2. Remove the 'example-' prefix from its filename
 3. Modify the file to enable properties of the integration tests that you're interested in.
 4. Re-run "mvn clean install".

### Contributing

Please see [CONTRIBUTE.md](CONTRIBUTE.md)
