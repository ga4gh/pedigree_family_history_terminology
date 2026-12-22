# KIN - The Family History Relations Ontology

__IMPORTANT NOTE: The layout and contents of this repository are still under discussion and the artifacts contained in it are in pre-alpha stage.__

## Availability

The latest version of the ontology can always be found at: [http://purl.org/ga4gh/kin.owl](http://purl.org/ga4gh/kin.owl).

## Version

KIN has one version string, a release date in `YYYY-MM-DD` form. It is the value of `owl:versionInfo` in the ontology header and the date segment of the version IRI (`http://purl.org/ga4gh/rel/releases/<version>/kin.owl`). Data that cite KIN terms, such as a GA4GH Pedigree, record this string as the version of the code system. A test checks that the two places agree.

Identifiers are never reused or renumbered. [docs/migration-to-v1.md](docs/migration-to-v1.md) lists every identifier whose label, position or status changed in v1. No released identifier changes meaning.

## What is KIN?

KIN is a family relations ontology developed as part of the [Global Alliance for Genomics and Health Pedigree Standard project](https://github.com/ga4gh/pedigree). It allows using an OWL reasoner to automatically validate a family history graph and infer new relations.

## Project Structure

The project contains these parts:
 - The OWL ontology file, written in OWL functional notation, available in the `src/main/resources` folder.
 - The unit test cases, written in Java, in `src/test/java/org/ga4gh/rel/OntologyTest.java`. The original tests use the JFact reasoner. The tests that check what the ontology entails use the HermiT reasoner, because JFact does not return every entailed relation for properties that take part in property chains.
 - Mappings to other code systems, in the `mappings` folder.
 - The migration table for v1, in the `docs` folder.

## Ontology Design

The KIN ontology contains mostly object properties that represent the family relations in a pedigree. No individuals are included in the core ontology and when individuals are required, to implement a test, for example, these are created programmatically and discarded after the test has finished.

### Direction of terms

Every active object property is exactly one of:
 - declared symmetric (for example `isPartnerOf`), so it has no direction;
 - paired with a declared inverse (for example `isAdoptiveParentOf` and `isAdoptedChildOf`), so either term states the relationship and it is stated once;
 - annotated with an `rdfs:comment` that starts with "No inverse" and says why.

A test enforces this for every active term.

### Subsets used by the GA4GH Pedigree model

KIN is a complete vocabulary of family relations. The GA4GH Pedigree model accepts only a subset of it in each of its two relationship fields, because egg and sperm parentage, and every relationship derived from them, are stated in the Pedigree with the parent fields of each individual. The subsets are declared in the ontology with `oboInOwl:inSubset` annotations:

 - `pedigree_biological_relationship`: `KIN_005` isGestationalCarrierOf and `KIN_029` isMitochondrialDonorOf.
 - `pedigree_social_legal_relationship`: `KIN_019` isSocialLegalRelativeOf and every active term under it.

A test pins the membership of both subsets.

## Mappings

Preliminary mappings are in the [mappings/](mappings/) directory.

## Contributing

The main requirement to run the project locally is to have Maven installed.

The easiest way to contribute is to clone the project, create a new branch and work on either the OWL file of the test cases. The OWL file can be modified using Protégé or any text editor. The test cases are written in Java.

When you are finished making changes you can run the tests using `mvn test` and make sure everything is working properly. Once you are satisfied with your changes please submit a pull request for review.
