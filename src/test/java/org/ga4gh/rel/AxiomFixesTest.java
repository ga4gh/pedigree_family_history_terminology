package org.ga4gh.rel;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.semanticweb.owlapi.model.*;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the axiom fixes proposed in docs/kin-obo-proposed-changes.md ("Axiom fixes found in review").
 */
class AxiomFixesTest extends AbstractOntologyTest {

	@AfterEach
	public void tearDown() {
		// Always dispose of reasoner
		reasoner.dispose();
	}

	/**
	 * Fix 1. Sex was defined as exactly Female or Male, so a sex value recorded as UnknownSex or OtherSex was forced
	 * to be female or male. This test creates:
	 *
	 * Bart -> has sex -> bartSex
	 * bartSex : UnknownSex, not Female, not Male
	 *
	 * The ontology should be consistent.
	 */
	@Test
	public void testUnknownSexNeedNotBeFemaleOrMale() {
		assertSexValueConsistent("KIN_992");
	}

	/**
	 * Fix 1, as for {@link #testUnknownSexNeedNotBeFemaleOrMale()} but for OtherSex.
	 */
	@Test
	public void testOtherSexNeedNotBeFemaleOrMale() {
		assertSexValueConsistent("KIN_991");
	}

	/**
	 * Fixes 2 and 3. Relations that are both symmetric and transitive make everyone with one such relation related to
	 * themselves. This test creates:
	 *
	 * Bart -> relation -> Lisa
	 *
	 * for relative, full sibling and each multiple birth sibling relation, and checks that Bart is not inferred to be
	 * related to himself.
	 */
	@Test
	public void testNoOneIsTheirOwnSiblingOrRelative() {
		for (String id : Arrays.asList("KIN_001", "KIN_008", "KIN_009", "KIN_010", "KIN_011")) {
			OWLObjectProperty op = getNamedObjectProperty(id);
			OWLNamedIndividual bart = getNamedIndividual("Bart_" + id);
			OWLNamedIndividual lisa = getNamedIndividual("Lisa_" + id);
			addAxioms(dataFactory.getOWLObjectPropertyAssertionAxiom(op, bart, lisa));

			assertTrue(reasoner.isConsistent());
			assertFalse(containsNamedIndividual(getObjectPropertyValues(bart, op), "Bart_" + id),
				"Bart is inferred to be related to himself by " + id);
		}
	}

	/**
	 * Fix 4. Multiple birth siblings, such as litter-mates or twins with different fathers, are not necessarily full
	 * siblings. This test creates:
	 *
	 * Bart -> multiple birth sibling -> Lisa
	 *
	 * and checks that Bart is not inferred to be a full sibling of Lisa, while monozygotic siblings still are.
	 */
	@Test
	public void testMultipleBirthSiblingsNeedNotBeFullSiblings() {
		OWLObjectProperty fullSibling = getNamedObjectProperty("KIN_008");
		OWLNamedIndividual bart = getNamedIndividual("Bart");
		OWLNamedIndividual lisa = getNamedIndividual("Lisa");
		OWLNamedIndividual pat = getNamedIndividual("Patty");
		OWLNamedIndividual selma = getNamedIndividual("Selma");
		addAxioms(
			dataFactory.getOWLObjectPropertyAssertionAxiom(getNamedObjectProperty("KIN_009"), bart, lisa),
			dataFactory.getOWLObjectPropertyAssertionAxiom(getNamedObjectProperty("KIN_010"), pat, selma));

		assertTrue(reasoner.isConsistent());
		assertTrue(containsNamedIndividual(getObjectPropertyValues(bart, getNamedObjectProperty("KIN_007")), "Lisa"));
		assertFalse(containsNamedIndividual(getObjectPropertyValues(bart, fullSibling), "Lisa"));
		assertTrue(containsNamedIndividual(getObjectPropertyValues(pat, fullSibling), "Selma"));
	}

	/**
	 * Fix 6. Parental sibling had no property chain, so aunts and uncles were never inferred. This test creates:
	 *
	 * Patty -> biological sibling -> Marge
	 * Marge -> biological parent -> Bart
	 *
	 * and checks for the inferred edge Patty -> parental sibling -> Bart.
	 */
	@Test
	public void testParentalSiblingInference() {
		OWLNamedIndividual patty = getNamedIndividual("Patty");
		OWLNamedIndividual marge = getNamedIndividual("Marge");
		OWLNamedIndividual bart = getNamedIndividual("Bart");
		addAxioms(
			dataFactory.getOWLObjectPropertyAssertionAxiom(getNamedObjectProperty("KIN_007"), patty, marge),
			dataFactory.getOWLObjectPropertyAssertionAxiom(getNamedObjectProperty("KIN_003"), marge, bart));

		assertTrue(reasoner.isConsistent());
		assertTrue(containsNamedIndividual(getObjectPropertyValues(patty, getNamedObjectProperty("KIN_013")), "Bart"));
	}

	/**
	 * Fix 7. has sex had no range. This test creates Bart -> has sex -> bartSex and checks that bartSex is inferred
	 * to be a Sex.
	 */
	@Test
	public void testHasSexRange() {
		OWLNamedIndividual bart = getNamedIndividual("Bart");
		OWLNamedIndividual bartSex = getNamedIndividual("bartSex");
		addAxioms(dataFactory.getOWLObjectPropertyAssertionAxiom(getNamedObjectProperty("KIN_031"), bart, bartSex));

		assertTrue(reasoner.isConsistent());
		assertTrue(containsNamedIndividual(reasoner.getInstances(getNamedClass("KIN_997"), false), "bartSex"));
	}

	/**
	 * Fix 8. The gestational carrier relation constrained the child, not the carrier, to be a woman. This test
	 * creates:
	 *
	 * Marge -> gestational carrier of -> Bart
	 * Bart -> has sex -> bartSex, bartSex : Male
	 *
	 * The ontology should be consistent, and Marge should be inferred to be a Woman.
	 */
	@Test
	public void testGestationalCarrierIsTheWoman() {
		OWLClass person = getNamedClass("KIN_998");
		OWLNamedIndividual marge = getNamedIndividual("Marge");
		OWLNamedIndividual bart = getNamedIndividual("Bart");
		OWLNamedIndividual bartSex = getNamedIndividual("bartSex");
		addAxioms(
			dataFactory.getOWLClassAssertionAxiom(person, marge),
			dataFactory.getOWLClassAssertionAxiom(person, bart),
			dataFactory.getOWLObjectPropertyAssertionAxiom(getNamedObjectProperty("KIN_005"), marge, bart),
			dataFactory.getOWLObjectPropertyAssertionAxiom(getNamedObjectProperty("KIN_031"), bart, bartSex),
			dataFactory.getOWLClassAssertionAxiom(getNamedClass("KIN_996"), bartSex));

		assertTrue(reasoner.isConsistent());
		assertTrue(containsNamedIndividual(reasoner.getInstances(getNamedClass("KIN_993"), false), "Marge"));
	}

	private void assertSexValueConsistent(String sexClassId) {
		OWLNamedIndividual bart = getNamedIndividual("Bart");
		OWLNamedIndividual bartSex = getNamedIndividual("bartSex");
		addAxioms(
			dataFactory.getOWLObjectPropertyAssertionAxiom(getNamedObjectProperty("KIN_031"), bart, bartSex),
			dataFactory.getOWLClassAssertionAxiom(getNamedClass(sexClassId), bartSex),
			dataFactory.getOWLClassAssertionAxiom(dataFactory.getOWLObjectComplementOf(getNamedClass("KIN_995")), bartSex),
			dataFactory.getOWLClassAssertionAxiom(dataFactory.getOWLObjectComplementOf(getNamedClass("KIN_996")), bartSex));

		assertTrue(reasoner.isConsistent());
	}

	private void addAxioms(OWLAxiom... axioms) {
		Set<OWLAxiom> set = new HashSet<>(Arrays.asList(axioms));
		manager.addAxioms(fhOntology, set.stream());
		reasoner.flush();
		reasoner.precomputeInferences();
	}
}
