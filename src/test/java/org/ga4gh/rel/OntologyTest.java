package org.ga4gh.rel;

import org.junit.jupiter.api.Test;
import org.semanticweb.owlapi.model.*;
import org.semanticweb.owlapi.profiles.OWL2DLProfile;
import org.semanticweb.owlapi.profiles.OWLProfileReport;
import org.semanticweb.owlapi.profiles.OWLProfileViolation;
import org.semanticweb.owlapi.reasoner.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Main class used to define ontology tests.
 */
class OntologyTest extends AbstractOntologyTest {

	/**
	 * Tests that the ontology is in the DL profile.
	 */
	@Test
	public void testInDl() {
		OWL2DLProfile dlp = new OWL2DLProfile();
		OWLProfileReport report = dlp.checkOntology(fhOntology);

		if (!report.isInProfile()) {
			System.out.println("The ontology is not in the DL profile and has the following violations:");
			for (OWLProfileViolation violation : report.getViolations()) {
				System.out.println(violation);
			}
		}

		assertTrue(report.isInProfile());
	}

	/**
	 * KIN has one version string: a release date (YYYY-MM-DD). It is the value of owl:versionInfo and the date
	 * segment of the version IRI. Data that cite KIN terms carry this string as the version of the code system.
	 */
	@Test
	public void testVersionIsConsistent() {
		List<String> versionInfo = fhOntology.annotations()
			.filter(a -> a.getProperty().getIRI().toString().equals("http://www.w3.org/2002/07/owl#versionInfo"))
			.map(a -> a.getValue().asLiteral().get().getLiteral())
			.collect(Collectors.toList());
		assertEquals(1, versionInfo.size());
		String version = versionInfo.get(0);
		assertTrue(version.matches("\\d{4}-\\d{2}-\\d{2}"), "owl:versionInfo is not a YYYY-MM-DD date: " + version);

		assertTrue(fhOntology.getOntologyID().getVersionIRI().isPresent());
		String versionIri = fhOntology.getOntologyID().getVersionIRI().get().toString();
		assertTrue(versionIri.endsWith("/releases/" + version + "/kin.owl"),
			"Version IRI " + versionIri + " does not carry the version " + version);
	}

	/**
	 * Deprecated terms follow one convention: the identifier stays, the label starts with "obsolete", and
	 * oboInOwl:consider points to the active term or terms to use in its place. KIN_031 (hasSex) has no
	 * replacement inside KIN.
	 */
	@Test
	public void testDeprecatedTermsFollowOneConvention() {
		Set<OWLObjectProperty> active = new HashSet<>(getActiveObjectProperties());
		List<OWLObjectProperty> deprecated = fhOntology.objectPropertiesInSignature()
			.filter(op -> op.getIRI().toString().startsWith(FH_IRI.toString()))
			.filter(op -> !active.contains(op))
			.collect(Collectors.toList());
		assertFalse(deprecated.isEmpty());

		for (OWLObjectProperty op : deprecated) {
			String id = op.getIRI().getShortForm();
			List<String> labels = fhOntology.annotationAssertionAxioms(op.getIRI())
				.filter(a -> a.getProperty().isLabel())
				.map(a -> a.getValue().asLiteral().get().getLiteral())
				.collect(Collectors.toList());
			assertEquals(1, labels.size(), id + " does not have exactly one label");
			assertTrue(labels.get(0).startsWith("obsolete "), id + " has a label without the obsolete prefix");

			List<IRI> consider = fhOntology.annotationAssertionAxioms(op.getIRI())
				.filter(a -> a.getProperty().getIRI().toString()
					.equals("http://www.geneontology.org/formats/oboInOwl#consider"))
				.map(a -> a.getValue().asIRI().get())
				.collect(Collectors.toList());
			if (!id.equals("KIN_031")) {
				assertFalse(consider.isEmpty(), id + " does not say which term to consider in its place");
			}
			for (IRI target : consider) {
				assertTrue(active.contains(dataFactory.getOWLObjectProperty(target)),
					id + " points to " + target.getShortForm() + ", which is not an active term");
			}
			assertEquals(0, fhOntology.axioms(op).count(), id + " still has logical axioms");
		}
		reasoner.dispose();
	}

	/**
	 * Proposed, under review. The three older donor terms are deprecated: the donor role is stated with KIN_222
	 * (isGameteDonorOf) and the biological fact with a separate term. Each deprecated term points, with
	 * oboInOwl:consider, to the active terms that replace it together.
	 */
	@Test
	public void testDeprecatedDonorTermsPointToTheirReplacements() {
		Set<String> active = getActiveObjectProperties().stream()
			.map(op -> op.getIRI().getShortForm())
			.collect(Collectors.toSet());

		for (String id : Arrays.asList("KIN_004", "KIN_006", "KIN_038")) {
			assertFalse(active.contains(id), id + " is not deprecated");
			Set<String> consider = fhOntology.annotationAssertionAxioms(getNamedObjectProperty(id).getIRI())
				.filter(a -> a.getProperty().getIRI().toString()
					.equals("http://www.geneontology.org/formats/oboInOwl#consider"))
				.map(a -> a.getValue().asIRI().get().getShortForm())
				.collect(Collectors.toSet());
			assertEquals(2, consider.size(), id + " does not name two terms to consider");
			assertTrue(consider.contains("KIN_222"), id + " does not point to KIN_222");
			assertTrue(active.containsAll(consider), id + " points to a term that is not active: " + consider);
		}
		reasoner.dispose();
	}

	/**
	 * This test checks that the ontology is inconsistent when an invalid family graph is created. In this case, the
	 * following graph is created:
	 *
	 * Homer -> biological parent -> Bart
	 * Bart -> biological parent -> Homer
	 *
	 * The reasoner should indicate that the ontology is inconsistent because a person cannot be the biological parent and
	 * biological child of another.
	 *
	 */
	@Test
	public void testInvalidRelation() {
		try {
			// Add individuals
			OWLClass person = getNamedClass("KIN_998");
			OWLNamedIndividual bart = getNamedIndividual("Bart");
			OWLNamedIndividual homer = getNamedIndividual("Homer");

			Set<OWLAxiom> axioms = new HashSet<>();
			axioms.add(dataFactory.getOWLClassAssertionAxiom(person, bart));
			axioms.add(dataFactory.getOWLClassAssertionAxiom(person, homer));

			// KIN_003 = isBiologicalParentOf
			OWLObjectProperty biologicalParent = getNamedObjectProperty("KIN_003");
			axioms.add(dataFactory.getOWLObjectPropertyAssertionAxiom(biologicalParent, homer, bart));

			OWLObjectProperty biologicalChild = getNamedObjectProperty("KIN_032");
			axioms.add(dataFactory.getOWLObjectPropertyAssertionAxiom(biologicalChild, homer, bart));

			manager.addAxioms(fhOntology, axioms.stream());

			// Flush, classify and check consistency
			reasoner.flush();
			reasoner.precomputeInferences();
			assertFalse(reasoner.isConsistent());
		} catch (Error e) {
			e.printStackTrace();
			fail();
		} finally {
			// Always dispose of reasoner
			reasoner.dispose();
		}
	}

	/**
	 * This test checks that the reasoner infers the grandparent relation. The following graph is created:
	 *
	 * Homer -> biological parent -> Bart
	 * Abe -> biological parent -> Homer
	 *
	 * The test then checks for the presence of the following inferred edge:
	 *
	 * Abe -> grandparent -> Bart
	 *
	 */
	@Test
	public void testGrandparentInference() {
		try {
			// Add individuals
			OWLClass person = getNamedClass("KIN_998");
			OWLNamedIndividual bart = getNamedIndividual("Bart");
			OWLNamedIndividual homer = getNamedIndividual("Homer");
			OWLNamedIndividual abe = getNamedIndividual("Abe");

			Set<OWLAxiom> axioms = new HashSet<>();
			axioms.add(dataFactory.getOWLClassAssertionAxiom(person, bart));
			axioms.add(dataFactory.getOWLClassAssertionAxiom(person, homer));
			axioms.add(dataFactory.getOWLClassAssertionAxiom(person, abe));

			// KIN_003 = isBiologicalParentOf
			OWLObjectProperty biologicalParent = getNamedObjectProperty("KIN_003");
			axioms.add(dataFactory.getOWLObjectPropertyAssertionAxiom(biologicalParent, homer, bart));
			axioms.add(dataFactory.getOWLObjectPropertyAssertionAxiom(biologicalParent, abe, homer));

			manager.addAxioms(fhOntology, axioms.stream());

			// Flush, classify and check consistency
			reasoner.flush();
			reasoner.precomputeInferences();
			assertTrue(reasoner.isConsistent());

			// Get instances of people
			NodeSet<OWLNamedIndividual> individuals = reasoner.getInstances(person, true);
			abe = getNamedIndividual("Abe", individuals);
			// KIN_017 = isBiologicalGrandparentOf (labelled isGrandparentOf before v1; KIN_230 is the social/legal term)
			OWLObjectProperty op = getNamedObjectProperty("KIN_017");
			NodeSet<OWLNamedIndividual> values = getObjectPropertyValues(abe, op);

			// Verify that the reasoner has inferred the grandparent relation between Bart and Abe
			assertTrue(containsNamedIndividual(values, "Bart"));
		} catch (Error e) {
			e.printStackTrace();
			fail();
		} finally {
			// Always dispose of reasoner
			reasoner.dispose();
		}
	}

	/**
	 * Returns the active (non-deprecated) KIN object properties.
	 */
	private List<OWLObjectProperty> getActiveObjectProperties() {
		return fhOntology.objectPropertiesInSignature()
			.filter(op -> op.getIRI().toString().startsWith(FH_IRI.toString()))
			.filter(op -> fhOntology.annotationAssertionAxioms(op.getIRI())
				.noneMatch(OWLAnnotationAssertionAxiom::isDeprecatedIRIAssertion))
			.sorted()
			.collect(Collectors.toList());
	}

	/**
	 * Returns true if the property carries an rdfs:comment that starts with "No inverse".
	 */
	private boolean hasNoInverseNote(OWLObjectProperty op) {
		return fhOntology.annotationAssertionAxioms(op.getIRI())
			.filter(ax -> ax.getProperty().isComment())
			.map(ax -> ax.getValue().asLiteral())
			.anyMatch(lit -> lit.isPresent() && lit.get().getLiteral().startsWith("No inverse"));
	}

	/**
	 * Creates a HermiT reasoner over the ontology in its current state. The entailment tests below use HermiT because
	 * JFact does not return every entailed relation for properties that take part in property chains (for example, it
	 * does not derive the parent term KIN_017 from an asserted KIN_052).
	 */
	private OWLReasoner createHermitReasoner() {
		return new org.semanticweb.HermiT.ReasonerFactory().createReasoner(fhOntology);
	}

	/**
	 * Returns true if the reasoner entails the relation subject -> property -> object.
	 */
	private boolean isEntailed(OWLReasoner r, String propertyId, OWLNamedIndividual subject, OWLNamedIndividual object) {
		return r.isEntailed(dataFactory.getOWLObjectPropertyAssertionAxiom(getNamedObjectProperty(propertyId), subject,
			object));
	}

	/**
	 * Creates the named individuals, declares each a Person and all of them pairwise different, and returns them in
	 * the order given.
	 */
	private OWLNamedIndividual[] addPeople(Set<OWLAxiom> axioms, String... ids) {
		OWLClass person = getNamedClass("KIN_998");
		OWLNamedIndividual[] people = new OWLNamedIndividual[ids.length];
		for (int i = 0; i < ids.length; i++) {
			people[i] = getNamedIndividual(ids[i]);
			axioms.add(dataFactory.getOWLClassAssertionAxiom(person, people[i]));
		}
		if (people.length > 1) {
			axioms.add(dataFactory.getOWLDifferentIndividualsAxiom(people));
		}
		return people;
	}

	/**
	 * Adds the relation subject -> property -> object to the set of axioms.
	 */
	private void relate(Set<OWLAxiom> axioms, String propertyId, OWLNamedIndividual subject, OWLNamedIndividual object) {
		axioms.add(dataFactory.getOWLObjectPropertyAssertionAxiom(getNamedObjectProperty(propertyId), subject, object));
	}

	/**
	 * Every active object property must be exactly one of: declared symmetric, paired with a declared inverse, or
	 * documented as having no inverse (an rdfs:comment that starts with "No inverse").
	 */
	@Test
	public void testEveryActivePropertyDeclaresItsDirection() {
		List<String> failures = new ArrayList<>();
		for (OWLObjectProperty op : getActiveObjectProperties()) {
			boolean symmetric = fhOntology.symmetricObjectPropertyAxioms(op).findAny().isPresent();
			boolean inverse = fhOntology.inverseObjectPropertyAxioms(op).findAny().isPresent();
			boolean noInverse = hasNoInverseNote(op);
			int count = (symmetric ? 1 : 0) + (inverse ? 1 : 0) + (noInverse ? 1 : 0);
			if (count != 1) {
				failures.add(op.getIRI().getFragment() + " symmetric=" + symmetric + " inverse=" + inverse
					+ " noInverseNote=" + noInverse);
			}
		}
		assertTrue(failures.isEmpty(), "Properties that are not exactly one of symmetric, inverse-paired or "
			+ "documented as having no inverse: " + failures);
	}

	/**
	 * The lineage-specific cousin terms are not symmetric: A's maternal cousin can be B's paternal cousin. Asserting
	 * A -> maternal cousin -> B must not entail B -> maternal cousin -> A, while the symmetric parent term
	 * (biological cousin) must hold in both directions.
	 */
	@Test
	public void testMaternalCousinIsNotSymmetric() {
		Set<OWLAxiom> axioms = new HashSet<>();
		OWLNamedIndividual[] p = addPeople(axioms, "A", "B");
		OWLNamedIndividual a = p[0], b = p[1];

		// KIN_015 = isBiologicalMaternalCousinOf, KIN_014 = isBiologicalCousinOf
		relate(axioms, "KIN_015", a, b);
		manager.addAxioms(fhOntology, axioms.stream());

		OWLReasoner hermit = createHermitReasoner();
		try {
			assertTrue(hermit.isConsistent());
			assertFalse(isEntailed(hermit, "KIN_015", b, a));
			assertTrue(isEntailed(hermit, "KIN_014", a, b));
			assertTrue(isEntailed(hermit, "KIN_014", b, a));
		} finally {
			hermit.dispose();
			reasoner.dispose();
		}
	}

	/**
	 * KIN_224 (isEggParentOf) and KIN_225 (isSpermParentOf) state gamete parentage with no gestational or social
	 * meaning. An egg parent is a biological parent, and the maternal grandparent chain follows the egg parent.
	 *
	 * Mona -> biological parent -> Marge
	 * Marge -> egg parent -> Lisa
	 * Homer -> sperm parent -> Lisa
	 */
	@Test
	public void testGameteParentTerms() {
		Set<OWLAxiom> axioms = new HashSet<>();
		OWLNamedIndividual[] p = addPeople(axioms, "Mona", "Marge", "Homer", "Lisa");
		OWLNamedIndividual mona = p[0], marge = p[1], homer = p[2], lisa = p[3];

		relate(axioms, "KIN_003", mona, marge);
		relate(axioms, "KIN_224", marge, lisa);
		relate(axioms, "KIN_225", homer, lisa);
		manager.addAxioms(fhOntology, axioms.stream());

		OWLReasoner hermit = createHermitReasoner();
		try {
			assertTrue(hermit.isConsistent());
			// Egg parent and sperm parent are biological parents; the child relation is the inverse
			assertTrue(isEntailed(hermit, "KIN_003", marge, lisa));
			assertTrue(isEntailed(hermit, "KIN_003", homer, lisa));
			assertTrue(isEntailed(hermit, "KIN_032", lisa, marge));
			// KIN_052 = isBiologicalMaternalGrandparentOf, KIN_053 = isBiologicalPaternalGrandparentOf
			assertTrue(isEntailed(hermit, "KIN_052", mona, lisa));
			assertFalse(isEntailed(hermit, "KIN_053", mona, lisa));
			// Neither gamete term implies the mother or father term
			assertFalse(isEntailed(hermit, "KIN_027", marge, lisa));
			assertFalse(isEntailed(hermit, "KIN_028", homer, lisa));
		} finally {
			hermit.dispose();
			reasoner.dispose();
		}
	}

	/**
	 * An egg provider and a different person who carried the pregnancy are two people: the egg parent term
	 * (KIN_224) and the gestational carrier term (KIN_005) do not merge them. Two different people asserted as the
	 * egg parent of the same child are a contradiction, because a person has exactly one egg parent.
	 */
	@Test
	public void testEggParentAndGestationalCarrierAreNotMerged() {
		Set<OWLAxiom> axioms = new HashSet<>();
		OWLNamedIndividual[] p = addPeople(axioms, "EggParent", "Carrier", "Child");
		OWLNamedIndividual eggParent = p[0], carrier = p[1], child = p[2];

		relate(axioms, "KIN_224", eggParent, child);
		// KIN_005 = isGestationalCarrierOf
		relate(axioms, "KIN_005", carrier, child);
		manager.addAxioms(fhOntology, axioms.stream());

		OWLReasoner hermit = createHermitReasoner();
		try {
			assertTrue(hermit.isConsistent());
		} finally {
			hermit.dispose();
		}

		// A second, different egg parent for the same child is inconsistent
		manager.addAxiom(fhOntology, dataFactory.getOWLObjectPropertyAssertionAxiom(getNamedObjectProperty("KIN_224"),
			carrier, child));
		hermit = createHermitReasoner();
		try {
			assertFalse(hermit.isConsistent());
		} finally {
			hermit.dispose();
			reasoner.dispose();
		}
	}

	/**
	 * Triplets: A and B are monozygotic (KIN_010); C is polyzygotic (KIN_011) with A and with B. The ontology must
	 * stay consistent and must not infer that A and B are polyzygotic.
	 */
	@Test
	public void testMixedZygosityTriplets() {
		Set<OWLAxiom> axioms = new HashSet<>();
		OWLNamedIndividual[] p = addPeople(axioms, "A", "B", "C");
		OWLNamedIndividual a = p[0], b = p[1], c = p[2];

		relate(axioms, "KIN_010", a, b);
		relate(axioms, "KIN_011", c, a);
		relate(axioms, "KIN_011", c, b);
		manager.addAxioms(fhOntology, axioms.stream());

		OWLReasoner hermit = createHermitReasoner();
		try {
			assertTrue(hermit.isConsistent());
			// The asserted zygosity is symmetric and is not carried over to the other pair
			assertTrue(isEntailed(hermit, "KIN_010", b, a));
			assertTrue(isEntailed(hermit, "KIN_011", a, c));
			assertFalse(isEntailed(hermit, "KIN_011", a, b));
			assertFalse(isEntailed(hermit, "KIN_011", b, a));
			assertFalse(isEntailed(hermit, "KIN_010", a, c));
			assertFalse(isEntailed(hermit, "KIN_010", b, c));
			// All three pairs are multiple-birth siblings (KIN_009); the monozygotic pair are full siblings (KIN_008)
			assertTrue(isEntailed(hermit, "KIN_009", a, b));
			assertTrue(isEntailed(hermit, "KIN_009", a, c));
			assertTrue(isEntailed(hermit, "KIN_009", b, c));
			assertTrue(isEntailed(hermit, "KIN_008", a, b));
			// Nobody is their own sibling
			assertFalse(isEntailed(hermit, "KIN_009", a, a));
		} finally {
			hermit.dispose();
			reasoner.dispose();
		}
	}

	/**
	 * Two people carried in the same pregnancy (KIN_009) with different egg parents and different sperm parents. The
	 * ontology must stay consistent and must not infer that they are full or biological siblings.
	 */
	@Test
	public void testCoGestationWithDifferentGeneticParents() {
		Set<OWLAxiom> axioms = new HashSet<>();
		OWLNamedIndividual[] p = addPeople(axioms, "X", "Y", "EggParentX", "SpermParentX", "EggParentY", "SpermParentY");
		OWLNamedIndividual x = p[0], y = p[1];

		relate(axioms, "KIN_009", x, y);
		relate(axioms, "KIN_224", p[2], x);
		relate(axioms, "KIN_225", p[3], x);
		relate(axioms, "KIN_224", p[4], y);
		relate(axioms, "KIN_225", p[5], y);
		manager.addAxioms(fhOntology, axioms.stream());

		OWLReasoner hermit = createHermitReasoner();
		try {
			assertTrue(hermit.isConsistent());
			assertTrue(isEntailed(hermit, "KIN_009", y, x));
			assertTrue(isEntailed(hermit, "KIN_002", x, y));
			assertFalse(isEntailed(hermit, "KIN_008", x, y));
			assertFalse(isEntailed(hermit, "KIN_007", x, y));
		} finally {
			hermit.dispose();
			reasoner.dispose();
		}
	}

	/**
	 * A biological sibling of a biological parent is a parental sibling (KIN_013), and the child is that person's
	 * nibling (KIN_215). Full siblings are not inferred to be each other's cousins.
	 *
	 * Herb -> full sibling -> Homer
	 * Homer -> biological parent -> Bart, Lisa
	 * Herb -> biological parent -> Cousin
	 */
	@Test
	public void testParentalSiblingAndCousinInference() {
		Set<OWLAxiom> axioms = new HashSet<>();
		OWLNamedIndividual[] p = addPeople(axioms, "Herb", "Homer", "Bart", "Lisa", "Cousin");
		OWLNamedIndividual herb = p[0], homer = p[1], bart = p[2], lisa = p[3], cousin = p[4];

		relate(axioms, "KIN_008", herb, homer);
		relate(axioms, "KIN_003", homer, bart);
		relate(axioms, "KIN_003", homer, lisa);
		relate(axioms, "KIN_003", herb, cousin);
		manager.addAxioms(fhOntology, axioms.stream());

		OWLReasoner hermit = createHermitReasoner();
		try {
			assertTrue(hermit.isConsistent());
			assertTrue(isEntailed(hermit, "KIN_013", herb, bart));
			assertTrue(isEntailed(hermit, "KIN_215", bart, herb));
			// KIN_014 = isBiologicalCousinOf
			assertTrue(isEntailed(hermit, "KIN_014", bart, cousin));
			assertTrue(isEntailed(hermit, "KIN_014", cousin, lisa));
			assertFalse(isEntailed(hermit, "KIN_014", bart, lisa));
			assertFalse(isEntailed(hermit, "KIN_013", homer, bart));
			assertFalse(isEntailed(hermit, "KIN_008", homer, homer));
		} finally {
			hermit.dispose();
			reasoner.dispose();
		}
	}

	/**
	 * No identifier released before v1 changes branch in v1. Earlier drafts reused eight released biological
	 * identifiers for social/legal terms; that was undone before release. Each of the eight is under KIN_002
	 * (isBiologicalRelativeOf), keeps its pre-v1 label as an alternative label, and has a social/legal counterpart
	 * with a new identifier under KIN_019 (isSocialLegalRelativeOf). The draft identifiers that briefly carried the
	 * biological meaning are withdrawn and must not come back.
	 */
	@Test
	public void testRestoredIdentifiersAreBiological() {
		// restored identifier, pre-v1 label, social/legal counterpart
		String[][] restored = {
			{"KIN_013", "isParentalSiblingOf", "KIN_226"},
			{"KIN_014", "isCousinOf", "KIN_227"},
			{"KIN_015", "isMaternalCousinOf", "KIN_228"},
			{"KIN_016", "isPaternalCousinOf", "KIN_229"},
			{"KIN_017", "isGrandparentOf", "KIN_230"},
			{"KIN_018", "isGreatGrandparentOf", "KIN_231"},
			{"KIN_052", "isMaternalGrandparentOf", "KIN_232"},
			{"KIN_053", "isPaternalGrandparentOf", "KIN_233"},
		};
		OWLObjectProperty biologicalRoot = getNamedObjectProperty("KIN_002");
		OWLObjectProperty socialLegalRoot = getNamedObjectProperty("KIN_019");
		Set<OWLObjectProperty> active = new HashSet<>(getActiveObjectProperties());

		OWLReasoner hermit = createHermitReasoner();
		try {
			for (String[] row : restored) {
				OWLObjectProperty biological = getNamedObjectProperty(row[0]);
				OWLObjectProperty socialLegal = getNamedObjectProperty(row[2]);
				assertTrue(active.contains(biological), row[0] + " is not an active term");
				assertTrue(active.contains(socialLegal), row[2] + " is not an active term");

				assertTrue(hermit.isEntailed(dataFactory.getOWLSubObjectPropertyOfAxiom(biological, biologicalRoot)),
					row[0] + " is not under KIN_002");
				assertFalse(hermit.isEntailed(dataFactory.getOWLSubObjectPropertyOfAxiom(biological, socialLegalRoot)),
					row[0] + " is under KIN_019");
				assertTrue(hermit.isEntailed(dataFactory.getOWLSubObjectPropertyOfAxiom(socialLegal, socialLegalRoot)),
					row[2] + " is not under KIN_019");
				assertFalse(hermit.isEntailed(dataFactory.getOWLSubObjectPropertyOfAxiom(socialLegal, biologicalRoot)),
					row[2] + " is under KIN_002");

				Set<String> altLabels = fhOntology.annotationAssertionAxioms(biological.getIRI())
					.filter(a -> a.getProperty().getIRI().toString()
						.equals("http://www.w3.org/2004/02/skos/core#altLabel"))
					.map(a -> a.getValue().asLiteral().get().getLiteral())
					.collect(Collectors.toSet());
				assertTrue(altLabels.contains(row[1]), row[0] + " does not keep its pre-v1 label " + row[1]);
			}
		} finally {
			hermit.dispose();
			reasoner.dispose();
		}

		for (String id : Arrays.asList("KIN_200", "KIN_201", "KIN_204", "KIN_205", "KIN_206", "KIN_207", "KIN_208",
			"KIN_209", "KIN_210")) {
			assertFalse(fhOntology.containsEntityInSignature(IRI.create(FH_IRI + id)),
				id + " is a withdrawn draft identifier and must not be used");
		}
	}

	/**
	 * Genetic ancestry follows the egg and sperm parents, never the gestational carrier. The carrier here is a
	 * different person from the egg parent.
	 *
	 * EggGrandparent -> biological parent -> EggParent
	 * CarrierParent -> biological parent -> Carrier
	 * EggParent -> egg parent -> Child
	 * SpermParent -> sperm parent -> Child
	 * Carrier -> gestational carrier -> Child
	 */
	@Test
	public void testGeneticAncestryWithSeparateGestationalCarrier() {
		Set<OWLAxiom> axioms = new HashSet<>();
		OWLNamedIndividual[] p = addPeople(axioms, "EggGrandparent", "CarrierParent", "EggParent", "SpermParent",
			"Carrier", "Child");
		OWLNamedIndividual eggGrandparent = p[0], carrierParent = p[1], eggParent = p[2], spermParent = p[3],
			carrier = p[4], child = p[5];

		relate(axioms, "KIN_003", eggGrandparent, eggParent);
		relate(axioms, "KIN_003", carrierParent, carrier);
		relate(axioms, "KIN_224", eggParent, child);
		relate(axioms, "KIN_225", spermParent, child);
		// KIN_005 = isGestationalCarrierOf
		relate(axioms, "KIN_005", carrier, child);
		manager.addAxioms(fhOntology, axioms.stream());

		OWLReasoner hermit = createHermitReasoner();
		try {
			assertTrue(hermit.isConsistent());
			// The egg parent's parent is a biological grandparent, on the maternal (egg) line
			// KIN_017 = isBiologicalGrandparentOf, KIN_052 = isBiologicalMaternalGrandparentOf
			assertTrue(isEntailed(hermit, "KIN_017", eggGrandparent, child));
			assertTrue(isEntailed(hermit, "KIN_052", eggGrandparent, child));
			assertTrue(isEntailed(hermit, "KIN_036", child, eggGrandparent));
			// The carrier is not a parent, and the carrier's parent is not a grandparent
			assertFalse(isEntailed(hermit, "KIN_003", carrier, child));
			assertFalse(isEntailed(hermit, "KIN_224", carrier, child));
			assertFalse(isEntailed(hermit, "KIN_032", child, carrier));
			assertFalse(isEntailed(hermit, "KIN_017", carrierParent, child));
			assertFalse(isEntailed(hermit, "KIN_052", carrierParent, child));
			// The egg parent is not inferred to have carried the pregnancy
			assertFalse(isEntailed(hermit, "KIN_005", eggParent, child));
		} finally {
			hermit.dispose();
			reasoner.dispose();
		}
	}

	/**
	 * When two sources name different identifiers as the mother of one child, what the reasoner concludes depends
	 * on whether the identifiers are known to be different people (see "When sources disagree about a parent" in the
	 * README).
	 *
	 * OWL does not assume that two identifiers mean two people. A person has one egg parent, so without a statement
	 * that the two identifiers differ, the reasoner concludes that they are the same person, joins what is known
	 * about them, and reports no conflict. Once the individuals are declared different, the second claim is an
	 * inconsistency.
	 *
	 * SourceA_Mother -> biological mother -> Child
	 * SourceB_Mother -> biological mother -> Child
	 * SourceA_Mother -> partner -> Partner
	 */
	@Test
	public void testConflictingParentClaims() {
		OWLClass person = getNamedClass("KIN_998");
		OWLNamedIndividual motherA = getNamedIndividual("SourceA_Mother");
		OWLNamedIndividual motherB = getNamedIndividual("SourceB_Mother");
		OWLNamedIndividual partner = getNamedIndividual("Partner");
		OWLNamedIndividual child = getNamedIndividual("Child");

		// Nothing says that the four identifiers are four people
		Set<OWLAxiom> axioms = new HashSet<>();
		for (OWLNamedIndividual i : Arrays.asList(motherA, motherB, partner, child)) {
			axioms.add(dataFactory.getOWLClassAssertionAxiom(person, i));
		}
		// KIN_027 = isBiologicalMotherOf, KIN_026 = isPartnerOf
		relate(axioms, "KIN_027", motherA, child);
		relate(axioms, "KIN_027", motherB, child);
		relate(axioms, "KIN_026", motherA, partner);
		manager.addAxioms(fhOntology, axioms.stream());

		OWLReasoner hermit = createHermitReasoner();
		try {
			// No conflict is reported: the two identifiers are merged into one person
			assertTrue(hermit.isConsistent());
			assertTrue(hermit.isEntailed(dataFactory.getOWLSameIndividualAxiom(motherA, motherB)));
			// ... and what is known about one is now known about the other
			assertTrue(isEntailed(hermit, "KIN_026", motherB, partner));
		} finally {
			hermit.dispose();
		}

		// State that the individuals are different people: the second claim is now an inconsistency
		manager.addAxiom(fhOntology, dataFactory.getOWLDifferentIndividualsAxiom(motherA, motherB, partner, child));
		hermit = createHermitReasoner();
		try {
			assertFalse(hermit.isConsistent());
		} finally {
			hermit.dispose();
			reasoner.dispose();
		}
	}

	/**
	 * Returns the identifiers of the terms tagged (oboInOwl:inSubset) with the given Pedigree subset.
	 */
	private Set<String> getSubsetMembers(String subsetId) {
		IRI inSubset = IRI.create("http://www.geneontology.org/formats/oboInOwl#inSubset");
		IRI subset = IRI.create(FH_IRI + subsetId);
		return fhOntology.axioms(AxiomType.ANNOTATION_ASSERTION)
			.filter(ax -> ax.getProperty().getIRI().equals(inSubset))
			.filter(ax -> ax.getValue().asIRI().isPresent() && ax.getValue().asIRI().get().equals(subset))
			.map(ax -> ((IRI) ax.getSubject()).getFragment())
			.collect(Collectors.toCollection(TreeSet::new));
	}

	/**
	 * The two Pedigree subsets hold exactly the expected terms. Every member is an active (non-deprecated) object
	 * property, and sits in the matching branch: under KIN_002 for the biological subset, at or under KIN_019 for
	 * the social/legal subset.
	 */
	@Test
	public void testPedigreeSubsets() {
		Set<String> biological = getSubsetMembers("pedigree_biological_relationship");
		Set<String> socialLegal = getSubsetMembers("pedigree_social_legal_relationship");

		assertEquals(new TreeSet<>(Arrays.asList("KIN_005", "KIN_029")), biological);
		assertEquals(new TreeSet<>(Arrays.asList(
			"KIN_226", "KIN_227", "KIN_228", "KIN_229", "KIN_230", "KIN_231", "KIN_019", "KIN_020", "KIN_021",
			"KIN_022", "KIN_023", "KIN_024", "KIN_025", "KIN_026", "KIN_050", "KIN_232", "KIN_233", "KIN_056",
			"KIN_057", "KIN_213", "KIN_214", "KIN_216", "KIN_217", "KIN_218", "KIN_219", "KIN_220", "KIN_221",
			"KIN_222", "KIN_223")),
			socialLegal);

		Set<String> active = getActiveObjectProperties().stream()
			.map(op -> op.getIRI().getFragment())
			.collect(Collectors.toSet());
		assertTrue(active.containsAll(biological), "Biological subset holds a deprecated or undeclared term");
		assertTrue(active.containsAll(socialLegal), "Social/legal subset holds a deprecated or undeclared term");

		OWLReasoner hermit = createHermitReasoner();
		try {
			OWLObjectProperty biologicalRoot = getNamedObjectProperty("KIN_002");
			OWLObjectProperty socialLegalRoot = getNamedObjectProperty("KIN_019");
			for (String id : biological) {
				assertTrue(hermit.isEntailed(dataFactory.getOWLSubObjectPropertyOfAxiom(getNamedObjectProperty(id),
					biologicalRoot)), id + " is not under KIN_002");
			}
			for (String id : socialLegal) {
				assertTrue(hermit.isEntailed(dataFactory.getOWLSubObjectPropertyOfAxiom(getNamedObjectProperty(id),
					socialLegalRoot)), id + " is not at or under KIN_019");
			}
			// Every active term at or under KIN_019 is in the social/legal subset
			for (OWLObjectProperty op : getActiveObjectProperties()) {
				if (hermit.isEntailed(dataFactory.getOWLSubObjectPropertyOfAxiom(op, socialLegalRoot))) {
					assertTrue(socialLegal.contains(op.getIRI().getFragment()),
						op.getIRI().getFragment() + " is under KIN_019 but not in the social/legal subset");
				}
			}
		} finally {
			hermit.dispose();
			reasoner.dispose();
		}
	}

	/**
	 * Donor conception: the donor role is a social/legal relation (KIN_222 isGameteDonorOf, with inverse KIN_223
	 * isDonorConceivedChildOf), stated alongside the biological fact (KIN_225 isSpermParentOf). The donor role does
	 * not imply any biological relation, and the biological relation does not imply the donor role.
	 */
	@Test
	public void testGameteDonorPair() {
		Set<OWLAxiom> axioms = new HashSet<>();
		OWLNamedIndividual[] p = addPeople(axioms, "Donor", "Child", "OtherChild");
		OWLNamedIndividual donor = p[0], child = p[1], otherChild = p[2];

		relate(axioms, "KIN_222", donor, child);
		relate(axioms, "KIN_225", donor, child);
		relate(axioms, "KIN_225", donor, otherChild);
		manager.addAxioms(fhOntology, axioms.stream());

		OWLReasoner hermit = createHermitReasoner();
		try {
			assertTrue(hermit.isConsistent());
			assertTrue(isEntailed(hermit, "KIN_223", child, donor));
			assertTrue(isEntailed(hermit, "KIN_019", donor, child));
			assertFalse(isEntailed(hermit, "KIN_222", child, donor));
			// Being a sperm parent does not make someone a donor
			assertFalse(isEntailed(hermit, "KIN_222", donor, otherChild));
			assertFalse(isEntailed(hermit, "KIN_019", donor, otherChild));
		} finally {
			hermit.dispose();
			reasoner.dispose();
		}
	}

}
