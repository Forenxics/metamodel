# Publishing this fork to Maven Central

The fork is published on the **release branch** `release/5.3.4-forenxics.1`,
because that branch carries the publication coordinates. `master` keeps the
upstream lineage and stays legible as a diff against it.

This is the runbook. Every step says what it looks like when it goes wrong,
because the Portal's validation log is the only feedback a first publication
gives you, and it is much cheaper to read than to guess.

## 1. What is published

| | |
|---|---|
| GroupId | `com.forenxics.metamodel` |
| Parent artefactId | `metamodel` |
| Version | `5.3.4-forenxics.1` |
| Namespace to register | `com.forenxics` |
| Domain to prove | `forenxics.com` |
| Modules | 23 published modules + the parent POM |
| Plugin | `org.sonatype.central:central-publishing-maven-plugin:0.12.0` |

### The groupId is the exact reverse of the domain

The Portal proves ownership of a domain with a DNS TXT record, and it checks
**the domain whose exact reverse is the groupId**. A groupId of
`io.forenxics.metamodel` would ask for `forenxics.io`; a TXT record on
`forenxics.com` would not be seen by that check, and `forenxics.io` does
not resolve at all.

`forenxics.com` reverses to `com.forenxics`, so that is the namespace to
register - and one registered namespace covers every groupId under it, so
`com.forenxics.metamodel` needs no registration of its own.

## 2. The two secrets, and where each one goes

They are different secrets and they do not go in the same place.

| Secret | Where it goes | Why |
|---|---|---|
| **Portal user token** | `settings.xml`, in the `<server>` of id `central`, as `<password>` | The publishing plugin authenticates with it. The `<username>` is the portal user name. |
| **GPG passphrase** | the `MAVEN_GPG_PASSPHRASE` environment variable | The signing plugin reads it from there. The plugin's own `passphrase` parameter and the `gpg.passphrase` setting are **deprecated**, because they leak the secret. |

## 3. The steps

### 3.1 The account

<https://central.sonatype.com> - a social login or a user name and a password,
and an email that is actually read, because Sonatype uses it to confirm the
signup and to answer support mail.

### 3.2 The namespace and the domain proof

1. Account -> **View Namespaces** -> **Add Namespace** -> `com.forenxics`.
2. Copy the **Verification Key** the Portal assigns. It is per request; do not
   reuse an old one.
3. Put it in a TXT record **on `forenxics.com` itself**:

   | | |
   |---|---|
   | Type | `TXT` |
   | Name | `forenxics.com` - the exact domain, not a subdomain of it |
   | Value | the Verification Key, verbatim |

4. **Wait for the record to resolve before clicking Confirm.** The Portal
   caches a negative answer, and confirming early causes a delay.

Verification takes a few minutes. The TXT record can be deleted afterwards.

### 3.3 The signing key

```bash
gpg --full-gen-key
```

The Portal has **no key-upload page**: it fetches the public key from a
keyserver. Central lists `keyserver.ubuntu.com` as the supported one.

```bash
gpg --keyserver keyserver.ubuntu.com --send-keys <KEYID>
```

Two rules that are easy to miss:

* **The signing key must be the primary key.** If the key has a signing
  subkey, Maven and the Portal cannot verify against it - delete or revoke
  the subkey.
* The Portal verifies the signature by fetching the key from the keyserver, so
  the key must be there **before** the publication, not after.

### 3.4 The settings.xml

```xml
<?xml version="1.0" encoding="UTF-8"?>
<settings xmlns="http://maven.apache.org/SETTINGS/1.0.0"
          xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
          xsi:schemaLocation="http://maven.apache.org/SETTINGS/1.0.0
                              https://maven.apache.org/xsd/settings-1.0.0.xsd">
  <servers>
    <!--
      The id MUST match the publishingServerId in the root POM, which is
      "central". The password is the portal USER TOKEN - not the GPG
      passphrase.
    -->
    <server>
      <id>central</id>
      <username>YOUR_PORTAL_USER_NAME</username>
      <password>YOUR_PORTAL_USER_TOKEN</password>
    </server>
  </servers>
</settings>
```

### 3.5 The command

From the root of the release branch. The GnuPG executable has to be on the
PATH, or the signing plugin cannot even determine its version:

```bash
export MAVEN_GPG_PASSPHRASE='...'
mvn -B -DcentralPublish clean deploy
```

The `centralPublish` property switches on the `central-publish` profile,
which carries the two things a publication needs and an ordinary build does
not:

* **flatten-maven-plugin** - the Portal reads each module's POM as it is
  written to disk, and this reactor inherits its groupId and version from the
  parent. Without flattening, a child POM carries no coordinates of its own
  and the deployment is rejected with a *Correct Coordinates* failure.
* **maven-gpg-plugin** - the Portal requires every file it hosts to be signed,
  and the publishing plugin does not sign; it uploads.

An ordinary `mvn clean install` does neither, so the build stays green in CI
without a key.

### 3.6 Read the validation result

`autoPublish` is off, so the deployment stays **staged** after a successful
validation and a human presses **Publish**. The plugin still blocks until the
Portal reports the deployment *validated*.

Where to look: **Deployments** -> the deployment card -> **Validation Results**
-> **Refresh**. Validation should take a few minutes.

Then press **Publish**. The component appears on
`repo1.maven.org/maven2/com/forenxics/metamodel/<artifactId>/<version>/` and
in the search index within a few minutes.

## 4. What the bundle must contain

The Portal's requirements, and how to check them before uploading:

| Requirement | Check |
|---|---|
| a `.jar` per module | the module's `target/*.jar` |
| a `-sources.jar` per jar | `maven-source-plugin` attaches it |
| a `-javadoc.jar` per jar | `maven-javadoc-plugin` attaches it |
| a `.asc` for **every** file | `maven-gpg-plugin` signs them |
| `.md5` and `.sha1` per file | the publishing plugin writes them (`checksums` defaults to all four) |
| a POM with `name`, `description`, `url`, `licenses`, `developers`, `scm` | the root POM carries them |
| a POM whose groupId, artifactId and version are its own | flattening resolves the inheritance |

A bundle can be built and inspected **without any credential**:

```bash
mvn -B -DcentralPublish -DskipUpload=true clean deploy
```

The bundle is written to `target/central-publishing/central-bundle.zip`.

## 5. The failure modes

| What the Portal says | What it means |
|---|---|
| *Correct Coordinates* failure | the module's POM did not carry its own coordinates - flatten did not run |
| *version cannot be a SNAPSHOT* | the version ends in `-SNAPSHOT` |
| *POM metadata requirement failure* | `name`, `description`, `url`, `licenses`, `developers` or `scm` is missing |
| *signature is not valid* / *no signature found* | the files were not signed, or the key is not on the keyserver |
| *401* | the `<password>` is not a portal **user token**; a user name and password, or an old OSSRH token, no longer work |
| *failed to decrypt the key* | the passphrase did not reach the plugin - check `MAVEN_GPG_PASSPHRASE` |
| *bundle has content that does NOT have a .pom file* | Maven 3.10 with a plugin older than 0.12.0 |
| a GAV that is already published | **immutability** - Maven Central never changes a published artefact. Publish a new version. |

## 6. The Elasticsearch adapters, and the licence

The Elasticsearch adapters are published as they are. That is a decision, and
it is recorded here because it is not an accident:

* The **adapters** are Apache-2.0 code. They *declare* a dependency on the
  Elasticsearch client, and a dependency declaration is not a distribution -
  the client is fetched from Maven Central under Elastic's own coordinates.
  The Portal does not care what a dependency is licensed under.
* The **binary archive** of the `full` module is different: it copies every
  runtime jar of every adapter into one zip, and among those jars are the
  Elasticsearch ones, whose licence is the Server Side Public License and the
  Elastic License - not the Apache License this fork's own code carries.
  Repackaging them is redistribution, so the archive is **not attached** to
  the published artefact. It is still built, and it is still useful locally.
* Nothing of this touches the defects in `docs/DEFECT-REGISTER.md`. The
  identifier injection, the XXE exposures and the deserialisation defects are
  in MetaModel's own code, and they are fixed.

## 7. The rules the Portal enforces that a build does not

* **Maven 4.x publishes nothing.** The plugin builds, succeeds, and uploads
  nothing. Maven 3.9.x is what this project uses.
* **A published artefact is immutable.** There is no overwriting a version, and
  no fixing a bad publication in place. A mistake means a new version.
* **Deployment cards are deleted after 90 days.**
