package se.liu.ida.hefquin.mappings.rml;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.Property;
import org.apache.jena.rdf.model.RDFNode;
import org.apache.jena.rdf.model.Resource;
import org.apache.jena.rdf.model.Statement;
import org.apache.jena.vocabulary.RDF;

import se.liu.ida.hefquin.jenaext.ModelUtils;
import se.liu.ida.hefquin.mappings.rml.vocabulary.RMLVocab;

public class RMLNormalizer
{
	/**
	 * Changes the given RML description such that the description of the
	 * given triples map follows the normal form introduced in the following
	 * paper.
	 * <p>
	 * Sitt Min Oo and Olaf Hartig: "An Algebraic Foundation for Knowledge
	 * Graph Construction." In Proceedings of the 22nd European Semantic
	 * Web Conference (ESWC), 2025.
	 */
	public static void normalize( final Model rmlDescription, final Resource tm ) throws RMLParserException {
		Set<Resource> triplesMaps = Set.of(tm);

		expandShortcutsForClassIRIs( rmlDescription, triplesMaps );

		expandTermMapShortcuts( rmlDescription, triplesMaps );

		splitPredicateObjectMaps( rmlDescription, triplesMaps );

		resolveParentTriplesMapReferences( rmlDescription, triplesMaps );

		triplesMaps = splitTriplesMaps( rmlDescription, triplesMaps );

		triplesMaps = splitTriplesMapsForPredicateObjectGraphs( rmlDescription, triplesMaps );

		splitTriplesMapsForMultipleSubjectGraphs( rmlDescription, triplesMaps );
	}

	/**
	 * Expands the {@code rr:class} shortcuts for each of the given triples maps.
	 *
	 * @throws RMLParserException if a subject map cannot be retrieved
	 */
	public static void expandShortcutsForClassIRIs( final Model rmlDescription, final Set<Resource> triplesMaps ) throws RMLParserException {
		for ( final Resource tm : triplesMaps ) {
			expandShortcutsForClassIRIs(rmlDescription, tm);
		}
	}

	/**
	 * Expands the {@code rr:class} shortcuts on the subject map of the given
	 * triples map into predicate-object maps using {@code rdf:type}.
	 *
	 * @throws RMLParserException if the subject map cannot be retrieved
	 */
	public static void expandShortcutsForClassIRIs( final Model rmlDescription, final Resource tm ) throws RMLParserException {
		final Resource sm;
		try {
			sm = ModelUtils.getSingleMandatoryResourceProperty( tm, RMLVocab.subjectMap );
		}
		catch ( final IllegalArgumentException e ) {
			throw new RMLParserException( e.getMessage() );
		}

		final List<RDFNode> classes = sm.listProperties( RMLVocab.class_ ).mapWith( Statement::getObject ).toList();

		sm.removeAll( RMLVocab.class_ );

		for ( final RDFNode classNode : classes ) {
			final Resource pom = rmlDescription.createResource();

			tm.addProperty( RMLVocab.predicateObjectMap, pom );

			final Resource predicateMap = rmlDescription.createResource();
			pom.addProperty( RMLVocab.predicateMap, predicateMap );

			predicateMap.addProperty( RMLVocab.termType, RMLVocab.IRI );
			predicateMap.addProperty( RMLVocab.constant, RDF.type );

			final Resource objectMap = rmlDescription.createResource();
			pom.addProperty( RMLVocab.objectMap, objectMap );

			objectMap.addProperty( RMLVocab.termType, RMLVocab.IRI );
			objectMap.addProperty( RMLVocab.constant, classNode );
		}
	}

	/**
	 * Expands term map shortcuts for each of the given triples maps.
	 */
	public static void expandTermMapShortcuts( final Model rmlDescription, final Set<Resource> triplesMaps ) {
		for ( final Resource tm : triplesMaps ) {
			expandTermMapShortcuts(rmlDescription, tm);
		}
	}

	/**
	 * Expands direct subject, predicate, object and graph shortcuts into
	 * their corresponding term maps for the given triples map.
	 */
	public static void expandTermMapShortcuts( final Model rmlDescription, final Resource tm ) {
		final List<RDFNode> tmSubjects = tm.listProperties( RMLVocab.subject ).mapWith( Statement::getObject ).toList();

		tm.removeAll( RMLVocab.subject );

		for ( final RDFNode subject : tmSubjects ) {
			final Resource subjectMap = rmlDescription.createResource();

			tm.addProperty( RMLVocab.subjectMap, subjectMap );
			subjectMap.addProperty( RMLVocab.constant, subject );
		}

		final List<Resource> poms = tm.listProperties( RMLVocab.predicateObjectMap ).mapWith( Statement::getResource ).toList();

		for ( final Resource pom : poms ) {
			final List<RDFNode> predicates = pom.listProperties( RMLVocab.predicate ).mapWith( Statement::getObject ).toList();

			pom.removeAll( RMLVocab.predicate );

			final List<RDFNode> objects = pom.listProperties( RMLVocab.object ).mapWith( Statement::getObject ).toList();

			pom.removeAll( RMLVocab.object );

			for ( final RDFNode predicate : predicates ) {
				final Resource predicateMap = rmlDescription.createResource();

				pom.addProperty( RMLVocab.predicateMap, predicateMap );
				predicateMap.addProperty( RMLVocab.constant, predicate );
			}

			for ( final RDFNode object : objects ) {
				final Resource objectMap = rmlDescription.createResource();

				pom.addProperty( RMLVocab.objectMap, objectMap );
				objectMap.addProperty( RMLVocab.constant, object );
			}

			normalizeGraph( rmlDescription, pom );
		}

		final List<Resource> subjectMaps = tm.listProperties( RMLVocab.subjectMap ).mapWith( Statement::getResource ).toList();

		for ( final Resource sm : subjectMaps )
			normalizeGraph( rmlDescription, sm );
	}

	/**
	 * Splits the predicate-object maps of each of the given triples maps.
	 *
	 * @throws RMLParserException if a predicate map or object map cannot be retrieved
	 */
	public static void splitPredicateObjectMaps( final Model rmlDescription, final Set<Resource> triplesMaps ) throws RMLParserException {
		for ( final Resource tm : triplesMaps ) {
			splitPredicateObjectMaps(rmlDescription, tm);
		}
	}

	/**
	 * Splits the predicate-object maps of the given triples map by creating a new
	 * predicate-object map for each existing one, preserving its predicate map,
	 * object map, and graph maps.
	 *
	 * @throws RMLParserException if a predicate map or object map cannot be retrieved
	 */
	public static void splitPredicateObjectMaps( final Model rmlDescription, final Resource tm ) throws RMLParserException {
		final List<Resource> poms = tm.listProperties( RMLVocab.predicateObjectMap ).mapWith( Statement::getResource ).toList();

		for ( final Resource pom : poms ) {
			final Resource pm;
			try {
				pm = ModelUtils.getSingleMandatoryResourceProperty( pom, RMLVocab.predicateMap );
			}
			catch ( final IllegalArgumentException e ) {
				throw new RMLParserException( e.getMessage() );
			}
			final Resource om;
			try {
				om = ModelUtils.getSingleMandatoryResourceProperty( pom, RMLVocab.objectMap );
			}
			catch ( final IllegalArgumentException e ) {
				throw new RMLParserException( e.getMessage() );
			}

			final List<Resource> graphMaps = pom.listProperties( RMLVocab.graphMap ).mapWith( Statement::getResource ).toList();

			rmlDescription.remove( tm, RMLVocab.predicateObjectMap, pom );

			final Resource newPom = rmlDescription.createResource();

			tm.addProperty( RMLVocab.predicateObjectMap, newPom );

			newPom.addProperty( RMLVocab.predicateMap, pm );
			newPom.addProperty( RMLVocab.objectMap, om );

			for ( final Resource gm : graphMaps ) {
				newPom.addProperty( RMLVocab.graphMap, gm );
			}
		}
	}

	/**
	 * Resolves parent triples map references without join conditions for each
	 * of the given triples maps.
	 */
	public static void resolveParentTriplesMapReferences( final Model rmlDescription, final Set<Resource> triplesMaps ) {
		for ( final Resource tm : triplesMaps ) {
			resolveParentTriplesMapReferences(rmlDescription, tm);
		}
	}

	/**
	 * Resolves parent triples map references without join conditions in the
	 * given triples map by replacing them with object maps based on the
	 * subject maps of the referenced parent triples maps.
	 */
	public static void resolveParentTriplesMapReferences( final Model rmlDescription, final Resource tm ) {
		final List<Resource> poms = tm.listProperties( RMLVocab.predicateObjectMap ).mapWith( Statement::getResource ).toList();

		for ( final Resource pom : poms ) {
			final List<Resource> objectMaps = pom.listProperties( RMLVocab.objectMap ).mapWith( Statement::getResource ).toList();

			for ( final Resource om : objectMaps ) {
				if ( ! om.hasProperty( RMLVocab.parentTriplesMap ) || om.hasProperty( RMLVocab.joinCondition ) )
					continue;

				final List<Resource> parentTriplesMaps = om.listProperties( RMLVocab.parentTriplesMap ).mapWith( Statement::getResource ).toList();

				for ( final Resource ptm : parentTriplesMaps ) {
					final List<Resource> subjectMaps = ptm.listProperties( RMLVocab.subjectMap ).mapWith( Statement::getResource ).toList();

					for ( final Resource sm : subjectMaps ) {
						copyProperties(sm, om, List.of(RMLVocab.reference, RMLVocab.template, RMLVocab.constant));
					}

					rmlDescription.remove( om, RMLVocab.parentTriplesMap, ptm );
				}

				om.addProperty( RMLVocab.termType, RMLVocab.IRI );
			}
		}
	}

	/**
	 * Splits each triples map that has a logical source, a subject map, and at
	 * least one predicate-object map.
	 *
	 * For each matching triples map, creates a new blank-node triples map and moves
	 * its logical source, subject map, and predicate-object maps to it. Triples maps
	 * that do not match are left unchanged.
	 */
	public static Set<Resource> splitTriplesMaps( final Model rmlDescription, final Set<Resource> triplesMaps ) {
		final Set<Resource> result = new HashSet<>();

		for ( final Resource tm : triplesMaps ) {
			if ( tm.hasProperty( RMLVocab.logicalSource ) && tm.hasProperty( RMLVocab.subjectMap ) && tm.hasProperty( RMLVocab.predicateObjectMap ) ) {
				result.addAll(splitTriplesMaps(rmlDescription, tm));
			}
			else {
				result.add(tm);
			}
		}

		return result;
	}

	/**
	 * Creates a new blank-node triples map and moves the logical source,
	 * subject map, and predicate-object maps of the given triples map to it.
	 * This transformation is intended for triples maps that have all three
	 * types of properties.
	 */
	protected static Set<Resource> splitTriplesMaps( final Model rmlDescription, final Resource tm ) {
		final List<Resource> logicalSources = tm.listProperties( RMLVocab.logicalSource ).mapWith( Statement::getResource ).toList();

		final List<Resource> subjectMaps = tm.listProperties( RMLVocab.subjectMap ).mapWith( Statement::getResource ).toList();

		final List<Resource> poms = tm.listProperties( RMLVocab.predicateObjectMap ).mapWith( Statement::getResource ).toList();

		// Remove the original triples map properties
		rmlDescription.removeAll( tm, RDF.type, RMLVocab.TriplesMap );
		tm.removeAll( RMLVocab.logicalSource );
		tm.removeAll( RMLVocab.subjectMap );
		tm.removeAll( RMLVocab.predicateObjectMap );

		// Create a new triples map
		final Resource newTm = rmlDescription.createResource();

		for ( final Resource ls : logicalSources )
			newTm.addProperty( RMLVocab.logicalSource, ls );

		for ( final Resource sm : subjectMaps )
			newTm.addProperty( RMLVocab.subjectMap, sm );

		for ( final Resource pom : poms )
			newTm.addProperty( RMLVocab.predicateObjectMap, pom );

		return Set.of(newTm);
	}

	/**
	 * Splits each triples map that has a logical source, a subject map, and at
	 * least one predicate-object map containing a graph map.
	 *
	 * For each matching predicate-object map, creates a new triples map with a
	 * new subject map that combines the original subject map properties with the
	 * predicate-object map's graph maps. Predicate-object maps without graph maps
	 * remain on the original triples map. Triples maps that do not match are left
	 * unchanged.
	 */
	public static Set<Resource> splitTriplesMapsForPredicateObjectGraphs( final Model rmlDescription, final Set<Resource> triplesMaps ) {
		final Set<Resource> result = new HashSet<>();

		for ( final Resource tm : triplesMaps ) {
			final boolean matches = tm.hasProperty( RMLVocab.logicalSource )
								 && tm.hasProperty( RMLVocab.subjectMap )
								 && tm.listProperties( RMLVocab.predicateObjectMap )
									.mapWith( Statement::getResource )
									.toList()
									.stream()
									.anyMatch( pom -> pom.hasProperty( RMLVocab.graphMap ) );
			if ( matches ) {
				result.addAll(splitTriplesMapsForPredicateObjectGraphs(rmlDescription, tm));

				// Keep the original if it still has POMs.
				if ( tm.hasProperty( RMLVocab.predicateObjectMap ) )
					result.add( tm );
			}
			else {
				result.add(tm);
			}
		}

		return result;
	}

	/**
	 * Creates new triples maps for predicate-object maps containing graph maps.
	 * Each new triples map receives a new subject map containing the relevant
	 * properties of the original subject map and the graph maps from the
	 * corresponding predicate-object map. The processed predicate-object maps
	 * are moved to the new triples maps.
	 */
	protected static Set<Resource> splitTriplesMapsForPredicateObjectGraphs( final Model rmlDescription, final Resource tm ) {
		final Set<Resource> result = new HashSet<>();

		final List<Resource> logicalSources = tm.listProperties( RMLVocab.logicalSource ).mapWith( Statement::getResource ).toList();

		final List<Resource> subjectMaps = tm.listProperties( RMLVocab.subjectMap ).mapWith( Statement::getResource ).toList();

		final List<Resource> poms = tm.listProperties( RMLVocab.predicateObjectMap ).mapWith( Statement::getResource ).toList();

		for ( final Resource pom : poms ) {
			final List<Resource> pomGraphMaps = pom.listProperties( RMLVocab.graphMap ).mapWith( Statement::getResource ).toList();

			if ( pomGraphMaps.isEmpty() )
				continue;

			for ( final Resource sm : subjectMaps ) {
				final Resource newTm = rmlDescription.createResource();
				final Resource newSm = rmlDescription.createResource();

				copyProperties(sm, newSm, List.of(RMLVocab.reference, RMLVocab.template, RMLVocab.constant, RMLVocab.termType, RMLVocab.graphMap));

				for ( final Resource gm : pomGraphMaps ) {
					newSm.addProperty( RMLVocab.graphMap, gm );
					rmlDescription.remove( pom, RMLVocab.graphMap, gm );
				}

				for ( final Resource ls : logicalSources ) {
					newTm.addProperty( RMLVocab.logicalSource, ls );
				}

				newTm.addProperty( RMLVocab.subjectMap, newSm );
				newTm.addProperty( RMLVocab.predicateObjectMap, pom );

				result.add(newTm);

				rmlDescription.remove( tm, RMLVocab.predicateObjectMap, pom );
			}
		}

		return result;
	}

	/**
	 * Processes the given triples maps by creating separate triples maps for
	 * subject maps containing multiple distinct graph maps.
	 *
	 * For each applicable graph map, creates a new triples map with a new subject
	 * map containing the original subject map properties and that graph map.
	 * The corresponding graph map is removed from the original subject map.
	 */
	public static void splitTriplesMapsForMultipleSubjectGraphs( final Model rmlDescription, final Set<Resource> triplesMaps ) {
		for ( final Resource tm : triplesMaps ) {
			splitTriplesMapsForMultipleSubjectGraphs(rmlDescription, tm);
		}
	}

	/**
	 * Creates separate triples maps for subject maps containing multiple
	 * distinct graph maps in the given triples map.
	 *
	 * For each applicable graph map, creates a new triples map with a new subject
	 * map containing the original subject map properties and that graph map.
	 * The corresponding graph map is removed from the original subject map.
	 */
	protected static void splitTriplesMapsForMultipleSubjectGraphs( final Model rmlDescription, final Resource tm ) {
		final List<Resource> logicalSources = tm.listProperties(RMLVocab.logicalSource).mapWith(Statement::getResource).toList();

		final List<Resource> subjectMaps = tm.listProperties(RMLVocab.subjectMap).mapWith(Statement::getResource).toList();

		final List<Resource> poms = tm.listProperties(RMLVocab.predicateObjectMap).mapWith(Statement::getResource).toList();

		for ( final Resource sm : subjectMaps ) {
			final List<Resource> graphMaps = sm.listProperties(RMLVocab.graphMap).mapWith(Statement::getResource).toList();

			// The query requires two distinct graph maps.
			for ( final Resource gm1 : graphMaps ) {
				final boolean hasAnotherGraphMap = graphMaps.stream().anyMatch(gm2 -> !gm1.equals(gm2));

				if ( ! hasAnotherGraphMap )
					continue;

				for ( final Resource pom : poms ) {
					for ( final Resource ls : logicalSources ) {
						final Resource newTm = rmlDescription.createResource();
						final Resource newSm = rmlDescription.createResource();

						copyProperties(sm, newSm, List.of(RMLVocab.reference, RMLVocab.template, RMLVocab.constant, RMLVocab.termType));

						newSm.addProperty(RMLVocab.graphMap, gm1);

						newTm.addProperty(RMLVocab.logicalSource, ls);
						newTm.addProperty(RMLVocab.subjectMap, newSm);
						newTm.addProperty(RMLVocab.predicateObjectMap, pom);

					}
				}
			}

			// Remove only the graph-map relationship selected as gm1.
			for ( final Resource gm1 : graphMaps ) {
				if ( graphMaps.stream().anyMatch(gm2 -> ! gm1.equals(gm2)) )
					rmlDescription.remove(sm, RMLVocab.graphMap, gm1);
			}
		}
	}

	/**
	 * Normalizes the graph shortcut on the given term map by converting each
	 * {@code rr:graph} property into an {@code rr:graphMap} containing the
	 * corresponding value as an {@code rr:constant}.
	 */
	private static void normalizeGraph( final Model model, final Resource termMap ) {
		final List<RDFNode> graphs = termMap.listProperties( RMLVocab.graph ).mapWith( Statement::getObject ).toList();

		termMap.removeAll( RMLVocab.graph );

		for ( final RDFNode graph : graphs ) {
			final Resource graphMap = model.createResource();

			termMap.addProperty( RMLVocab.graphMap, graphMap );
			graphMap.addProperty( RMLVocab.constant, graph );
		}
	}

	/**
	 * Copies all values of the specified properties from a source resource
	 * to a destination resource.
	 */
	private static void copyProperties( final Resource source, final Resource destination, final List<Property> propertyList ) {
		for ( final Property property : propertyList ) {
			final List<RDFNode> values = source.listProperties( property ).mapWith( Statement::getObject ).toList();

			for ( final RDFNode value : values ) {
				destination.addProperty( property, value );
			}
		}
	}
}
