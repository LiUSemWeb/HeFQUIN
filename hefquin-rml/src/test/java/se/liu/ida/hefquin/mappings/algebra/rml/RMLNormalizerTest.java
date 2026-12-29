package se.liu.ida.hefquin.mappings.algebra.rml;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Set;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.rdf.model.Resource;
import org.apache.jena.rdf.model.Statement;
import org.apache.jena.vocabulary.RDF;
import org.junit.Test;

import se.liu.ida.hefquin.mappings.rml.RMLNormalizer;
import se.liu.ida.hefquin.mappings.rml.RMLParserException;
import se.liu.ida.hefquin.mappings.rml.vocabulary.RMLVocab;

public class RMLNormalizerTest
{
	@Test
	public void expandShortcutsForClassIRIs() throws RMLParserException {
		// Checks that each rr:class shortcut on the subject map is expanded into
		// a predicate-object map using rdf:type.

		// Set up
		final Model model = ModelFactory.createDefaultModel();

		final Resource tm = model.createResource();
		final Resource sm = model.createResource();

		final Resource class1 = model.createResource("http://example.org/Person");
		final Resource class2 = model.createResource("http://example.org/Employee");

		tm.addProperty(RMLVocab.subjectMap, sm);

		sm.addProperty(RMLVocab.class_, class1);
		sm.addProperty(RMLVocab.class_, class2);

		// Test
		RMLNormalizer.expandShortcutsForClassIRIs(model, Set.of(tm));

		// Check
		// The rr:class shortcuts should be removed.
		assertFalse( sm.hasProperty(RMLVocab.class_) );

		// Two predicate-object maps should have been created.
		final List<Resource> poms = tm.listProperties(RMLVocab.predicateObjectMap).mapWith(Statement::getResource).toList();

		assertEquals( 2, poms.size() );

		for (final Resource pom : poms) {
			final Resource pm = pom.getPropertyResourceValue(RMLVocab.predicateMap);
			final Resource om = pom.getPropertyResourceValue(RMLVocab.objectMap);

			assertNotNull( pm );
			assertNotNull( om );

			assertTrue( pm.hasProperty(RMLVocab.constant, RDF.type) );
			assertTrue( pm.hasProperty(RMLVocab.termType, RMLVocab.IRI) );

			assertTrue( om.hasProperty(RMLVocab.termType, RMLVocab.IRI) );
		}

		// Both original class values should be preserved as object-map constants.
		assertTrue( poms.stream().anyMatch(pom -> pom.getPropertyResourceValue(RMLVocab.objectMap).hasProperty(RMLVocab.constant, class1)) );

		assertTrue( poms.stream().anyMatch(pom -> pom.getPropertyResourceValue(RMLVocab.objectMap).hasProperty(RMLVocab.constant, class2)) );
	}

	@Test
	public void expandTermMapShortcuts() {
		// Checks that subject, predicate, object, and graph shortcuts are expanded
		// into their corresponding term maps with rr:constant values.

		// Set up
		final Model model = ModelFactory.createDefaultModel();

		final Resource tm = model.createResource();
		final Resource pom = model.createResource();

		final Resource subject = model.createResource("http://example.org/subject");
		final Resource predicate = model.createResource("http://example.org/predicate");
		final Resource object = model.createResource("http://example.org/object");
		final Resource graph = model.createResource("http://example.org/graph");

		tm.addProperty(RMLVocab.subject, subject);
		tm.addProperty(RMLVocab.predicateObjectMap, pom);

		pom.addProperty(RMLVocab.predicate, predicate);
		pom.addProperty(RMLVocab.object, object);

		pom.addProperty(RMLVocab.graph, graph);

		// Test
		RMLNormalizer.expandTermMapShortcuts(model, Set.of(tm));

		// Check
		// Subject shortcut should become a subject map.
		assertFalse( tm.hasProperty(RMLVocab.subject) );

		final Resource sm = tm.getPropertyResourceValue(RMLVocab.subjectMap);
		assertNotNull( sm );
		assertTrue( sm.hasProperty(RMLVocab.constant, subject) );

		// Predicate shortcut should become a predicate map.
		assertFalse( pom.hasProperty(RMLVocab.predicate) );

		final Resource pm = pom.getPropertyResourceValue(RMLVocab.predicateMap);
		assertNotNull( pm );
		assertTrue( pm.hasProperty(RMLVocab.constant, predicate) );

		// Object shortcut should become an object map.
		assertFalse( pom.hasProperty(RMLVocab.object) );

		final Resource om = pom.getPropertyResourceValue(RMLVocab.objectMap);
		assertNotNull( om );
		assertTrue( om.hasProperty(RMLVocab.constant, object) );

		// Convert the graph shortcut into a graph map on the same term map.
		assertFalse( pom.hasProperty(RMLVocab.graph) );

		final Resource gm = pom.getPropertyResourceValue(RMLVocab.graphMap);
		assertNotNull( gm );
		assertTrue( gm.hasProperty(RMLVocab.constant, graph) );
	}

	@Test
	public void splitPredicateObjectMaps() throws RMLParserException {
		// Checks that each predicate-object map is replaced with a new one
		// preserving its predicate map, object map, and graph maps.

		// Set up
		final Model model = ModelFactory.createDefaultModel();

		final Resource tm = model.createResource();

		final Resource pom1 = model.createResource();
		final Resource pom2 = model.createResource();

		final Resource pm1 = model.createResource();
		final Resource pm2 = model.createResource();

		final Resource om1 = model.createResource();
		final Resource om2 = model.createResource();

		final Resource gm1 = model.createResource();
		final Resource gm2 = model.createResource();

		pom1.addProperty(RMLVocab.predicateMap, pm1);
		pom1.addProperty(RMLVocab.objectMap, om1);
		pom1.addProperty(RMLVocab.graphMap, gm1);

		pom2.addProperty(RMLVocab.predicateMap, pm2);
		pom2.addProperty(RMLVocab.objectMap, om2);
		pom2.addProperty(RMLVocab.graphMap, gm2);

		tm.addProperty(RMLVocab.predicateObjectMap, pom1);
		tm.addProperty(RMLVocab.predicateObjectMap, pom2);

		// Test
		RMLNormalizer.splitPredicateObjectMaps(model, Set.of(tm));

		// Check
		final List<Resource> newPoms = tm.listProperties(RMLVocab.predicateObjectMap).mapWith(Statement::getResource).toList();

		assertEquals( 2, newPoms.size() );

		// Original POMs should no longer be linked to the triples map.
		assertFalse( tm.hasProperty(RMLVocab.predicateObjectMap, pom1) );
		assertFalse( tm.hasProperty(RMLVocab.predicateObjectMap, pom2) );

		// Each new POM should preserve its predicate map, object map, and graph map.
		assertTrue( newPoms.stream().anyMatch(pom -> pom.hasProperty(RMLVocab.predicateMap, pm1) && pom.hasProperty(RMLVocab.objectMap, om1) && pom.hasProperty(RMLVocab.graphMap, gm1)) );
		assertTrue( newPoms.stream().anyMatch(pom -> pom.hasProperty(RMLVocab.predicateMap, pm2) && pom.hasProperty(RMLVocab.objectMap, om2) && pom.hasProperty(RMLVocab.graphMap, gm2)) );
	}

	@Test
	public void resolveParentTriplesMapReferences() {
		// Checks that an object map referencing a parent triples map without
		// a join condition is replaced with an object map based on the parent’s
		// subject map.

		// Set up
		final Model model = ModelFactory.createDefaultModel();

		final Resource childTM = model.createResource();
		final Resource parentTM = model.createResource();

		final Resource childPOM = model.createResource();
		final Resource objectMap = model.createResource();
		final Resource parentSubjectMap = model.createResource();

		final Resource reference = model.createResource("http://example.org/reference");

		childTM.addProperty(RMLVocab.predicateObjectMap, childPOM);
		childPOM.addProperty(RMLVocab.objectMap, objectMap);

		objectMap.addProperty(RMLVocab.parentTriplesMap, parentTM);

		parentTM.addProperty(RMLVocab.subjectMap, parentSubjectMap);
		parentSubjectMap.addProperty(RMLVocab.reference, reference);

		// Test
		RMLNormalizer.resolveParentTriplesMapReferences(model, Set.of(childTM));

		// Check
		assertFalse(objectMap.hasProperty(RMLVocab.parentTriplesMap));

		final Resource newObjectMap = childPOM.getPropertyResourceValue(RMLVocab.objectMap);
		assertNotNull(newObjectMap);
		assertTrue(newObjectMap.hasProperty(RMLVocab.reference, reference));
		assertTrue(newObjectMap.hasProperty(RMLVocab.termType, RMLVocab.IRI));
	}

	@Test
	public void splitTriplesMaps() {
		// Checks that a triples map with a logical source, subject map, and
		// predicate-object maps is replaced with a new triples map containing them.

		// Set up
		final Model model = ModelFactory.createDefaultModel();

		final Resource tm = model.createResource();
		final Resource logicalSource = model.createResource();
		final Resource subjectMap = model.createResource();
		final Resource pom1 = model.createResource();
		final Resource pom2 = model.createResource();

		tm.addProperty(RMLVocab.logicalSource, logicalSource);
		tm.addProperty(RMLVocab.subjectMap, subjectMap);
		tm.addProperty(RMLVocab.predicateObjectMap, pom1);
		tm.addProperty(RMLVocab.predicateObjectMap, pom2);

		// Test
		final Set<Resource> newTriplesMaps = RMLNormalizer.splitTriplesMaps(model, Set.of(tm));

		// Check
		assertEquals( 1, newTriplesMaps.size() );

		final Resource newTM = newTriplesMaps.iterator().next();
		assertNotSame( tm, newTM );

		assertTrue( newTM.hasProperty(RMLVocab.logicalSource, logicalSource) );
		assertTrue( newTM.hasProperty(RMLVocab.subjectMap, subjectMap) );
		assertTrue( newTM.hasProperty(RMLVocab.predicateObjectMap, pom1) );
		assertTrue( newTM.hasProperty(RMLVocab.predicateObjectMap, pom2) );

		assertFalse( tm.hasProperty(RMLVocab.logicalSource) );
		assertFalse( tm.hasProperty(RMLVocab.subjectMap) );
		assertFalse( tm.hasProperty(RMLVocab.predicateObjectMap) );
	}

	@Test
	public void splitTriplesMapsForPredicateObjectGraphs() {
		// Checks that predicate-object maps with graph maps are moved to new
		// triples maps with new subject maps containing the corresponding graph maps.

		// Set up
		final Model model = ModelFactory.createDefaultModel();

		final Resource tm = model.createResource();
		final Resource logicalSource = model.createResource();
		final Resource subjectMap = model.createResource();

		final Resource pomWithGraph = model.createResource();
		final Resource pomWithoutGraph = model.createResource();

		final Resource predicateMap = model.createResource();
		final Resource objectMap = model.createResource();
		final Resource graphMap = model.createResource();

		tm.addProperty(RMLVocab.logicalSource, logicalSource);
		tm.addProperty(RMLVocab.subjectMap, subjectMap);
		tm.addProperty(RMLVocab.predicateObjectMap, pomWithGraph);
		tm.addProperty(RMLVocab.predicateObjectMap, pomWithoutGraph);

		pomWithGraph.addProperty(RMLVocab.predicateMap, predicateMap);
		pomWithGraph.addProperty(RMLVocab.objectMap, objectMap);
		pomWithGraph.addProperty(RMLVocab.graphMap, graphMap);

		// Test
		final Set<Resource> newTriplesMaps = RMLNormalizer.splitTriplesMapsForPredicateObjectGraphs(model, Set.of(tm));

		// Check
		assertEquals(2, newTriplesMaps.size());

		// The original triples map should retain the POM without a graph map.
		assertTrue( tm.hasProperty(RMLVocab.logicalSource, logicalSource) );
		assertTrue( tm.hasProperty(RMLVocab.subjectMap, subjectMap) );
		assertTrue( tm.hasProperty(RMLVocab.predicateObjectMap, pomWithoutGraph) );
		assertFalse( tm.hasProperty(RMLVocab.predicateObjectMap, pomWithGraph) );

		// The new triples map should contain a new subject map and the POM with its graph map.
		final Resource newTM = newTriplesMaps.stream()
				.filter(candidate -> candidate.hasProperty(RMLVocab.predicateObjectMap, pomWithGraph))
				.findFirst().orElseThrow();

		assertNotSame( tm, newTM );
		assertTrue( newTM.hasProperty(RMLVocab.logicalSource, logicalSource) );

		final Resource newSubjectMap = newTM.getPropertyResourceValue(RMLVocab.subjectMap);
		assertNotNull( newSubjectMap );
		assertNotSame( subjectMap, newSubjectMap );

		assertTrue( newSubjectMap.hasProperty(RMLVocab.graphMap, graphMap) );
	}

	@Test
	public void splitTriplesMapsForMultipleSubjectGraphs() {
		// Checks that a triples map with multiple subject graph maps is split into
		// separate triples maps, each with a subject map containing one graph map.

		// Set up
		final Model model = ModelFactory.createDefaultModel();

		final Resource tm = model.createResource();
		final Resource logicalSource = model.createResource();
		final Resource subjectMap = model.createResource();

		final Resource pom = model.createResource();

		final Resource graphMap1 = model.createResource();
		final Resource graphMap2 = model.createResource();

		subjectMap.addProperty(RMLVocab.graphMap, graphMap1);
		subjectMap.addProperty(RMLVocab.graphMap, graphMap2);

		tm.addProperty(RMLVocab.logicalSource, logicalSource);
		tm.addProperty(RMLVocab.subjectMap, subjectMap);
		tm.addProperty(RMLVocab.predicateObjectMap, pom);

		// Test
		RMLNormalizer.splitTriplesMapsForMultipleSubjectGraphs(model, Set.of(tm));

		// Check
		// The original subject map should no longer contain either graph map.
		assertFalse( subjectMap.hasProperty(RMLVocab.graphMap, graphMap1) );
		assertFalse( subjectMap.hasProperty(RMLVocab.graphMap, graphMap2) );

		// Each graph map should be represented by a new triples map.
		final List<Resource> newTriplesMaps = model.listSubjectsWithProperty(RMLVocab.logicalSource, logicalSource)
				.filterKeep(candidate -> !candidate.equals(tm))
				.toList();

		assertEquals( 2, newTriplesMaps.size() );

		assertTrue( newTriplesMaps.stream().anyMatch(newTM -> {
			final Resource newSubjectMap = newTM.getPropertyResourceValue(RMLVocab.subjectMap);
			return newSubjectMap != null
					&& newSubjectMap.hasProperty(RMLVocab.graphMap, graphMap1)
					&& newTM.hasProperty(RMLVocab.predicateObjectMap, pom);
		}) );

		assertTrue( newTriplesMaps.stream().anyMatch(newTM -> {
			final Resource newSubjectMap = newTM.getPropertyResourceValue(RMLVocab.subjectMap);
			return newSubjectMap != null
					&& newSubjectMap.hasProperty(RMLVocab.graphMap, graphMap2)
					&& newTM.hasProperty(RMLVocab.predicateObjectMap, pom);
		}) );
	}
}
