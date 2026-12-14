## Thank you!

Before anything else, thank you. Thank you for taking some of your precious time helping this project move forward.

This guide will help you get started with Apache MetaModel's development environment. You'll also find the set of rules you're expected to follow in order to submit improvements and fixes to Apache MetaModel.

### Starter issues to work on

The upstream mailing list and JIRA are closed — the ASF terminated the project on
16 June 2021, so `dev@metamodel.apache.org` reaches nobody and the JIRA project is
read-only. Work happens on this repository: open an issue here, or send a pull request.

* Take an issue from this repository's tracker, or open one.
* If you have something else on your mind, open an issue describing it.
* A security problem is **not** an issue: report it privately as
  [SECURITY.md](SECURITY.md) says.

### Build the code

Fork and clone the repository:

```
> git clone https://github.com/Forenxics/metamodel.git MetaModel
```

Try your first build:

```
> cd MetaModel
> mvn clean install
```

### Report issues and ideas

Please open an issue on this repository. That is a great way to bounce ideas and get
input to your contributions.

### Submitting your patch

When submitting your patch, keep in mind that it should be easy for others to review. Fork
this repository and post a [Pull Request](https://github.com/Forenxics/metamodel/pulls).

### About tests

Your patches receive extra points if there's a good set of unittests with it. It's important to ensure that any non-trivial part of our project is well covered with tests.

By default the build will include all self-contained tests, including some quick integration tests to embedded databases like H2, Derby, HSQLDB etc.

Some tests have external dependencies to running servers etc. Those tests can be configured by adding a file called **metamodel-integrationtest-configuration.properties** to your local user's home folder. You can take a look at the [example-metamodel-integrationtest-configuration.properties file](https://raw.githubusercontent.com/apache/metamodel/master/example-metamodel-integrationtest-configuration.properties) to see which properties are available in order to configure the external server connections.

### Coding guidelines

If you plan on submitting code, read this carefully. Please note it is not yet complete.

We stick to the [Google Java Style Guide](http://google-styleguide.googlecode.com/svn/trunk/javaguide.html), with a few modifications/exceptions:

* We often prefix instance variables with an underscore (_). This to easily distinguish between method local and instance variables, as well as avoiding the overuse of the 'this' keyword in e.g. setter methods.
* We format indentation using spaces, not tabs. We use 4 spaces for each indentation.
* We format line wrapping using a desired max line length of 120 characters.