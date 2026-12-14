package org.ga4gh.rel;

import org.junit.jupiter.api.Test;
import org.semanticweb.owlapi.model.*;
import org.semanticweb.owlapi.profiles.OWL2DLProfile;
import org.semanticweb.owlapi.profiles.OWLProfileReport;
import org.semanticweb.owlapi.profiles.OWLProfileViolation;
import org.semanticweb.owlapi.reasoner.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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

			// KIN_200 = isBiologicalParentOf (replaces deprecated KIN_003)
			OWLObjectProperty biologicalParent = getNamedObjectProperty("KIN_200");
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

			// KIN_200 = isBiologicalParentOf (replaces deprecated KIN_003)
			OWLObjectProperty biologicalParent = getNamedObjectProperty("KIN_200");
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
			// KIN_207 = isBiologicalGrandparentOf (replaces deprecated KIN_017 isGrandparentOf, now isSocialLegalGrandparentOf)
			OWLObjectProperty op = getNamedObjectProperty("KIN_207");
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
	 * does not derive the parent term KIN_207 from an asserted KIN_208).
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

		// KIN_205 = isBiologicalMaternalCousinOf, KIN_204 = isBiologicalCousinOf
		relate(axioms, "KIN_205", a, b);
		manager.addAxioms(fhOntology, axioms.stream());

		OWLReasoner hermit = createHermitReasoner();
		try {
			assertTrue(hermit.isConsistent());
			assertFalse(isEntailed(hermit, "KIN_205", b, a));
			assertTrue(isEntailed(hermit, "KIN_204", a, b));
			assertTrue(isEntailed(hermit, "KIN_204", b, a));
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

		relate(axioms, "KIN_200", mona, marge);
		relate(axioms, "KIN_224", marge, lisa);
		relate(axioms, "KIN_225", homer, lisa);
		manager.addAxioms(fhOntology, axioms.stream());

		OWLReasoner hermit = createHermitReasoner();
		try {
			assertTrue(hermit.isConsistent());
			// Egg parent and sperm parent are biological parents; the child relation is the inverse
			assertTrue(isEntailed(hermit, "KIN_200", marge, lisa));
			assertTrue(isEntailed(hermit, "KIN_200", homer, lisa));
			assertTrue(isEntailed(hermit, "KIN_032", lisa, marge));
			// KIN_208 = isBiologicalMaternalGrandparentOf, KIN_209 = isBiologicalPaternalGrandparentOf
			assertTrue(isEntailed(hermit, "KIN_208", mona, lisa));
			assertFalse(isEntailed(hermit, "KIN_209", mona, lisa));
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

}
