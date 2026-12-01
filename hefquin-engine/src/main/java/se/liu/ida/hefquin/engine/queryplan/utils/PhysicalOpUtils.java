package se.liu.ida.hefquin.engine.queryplan.utils;

import java.util.Set;

import org.apache.jena.sparql.core.Var;

import se.liu.ida.hefquin.base.query.BGP;
import se.liu.ida.hefquin.base.query.ExpectedVariables;
import se.liu.ida.hefquin.base.query.SPARQLGraphPattern;
import se.liu.ida.hefquin.base.query.TriplePattern;
import se.liu.ida.hefquin.base.query.utils.ExpectedVariablesUtils;
import se.liu.ida.hefquin.engine.queryplan.physical.PhysicalOperator.DuplicateRelatedBehavior;
import se.liu.ida.hefquin.federation.access.SPARQLRequest;

public class PhysicalOpUtils
{

	/**
	 * A left join can only be {@link DuplicateRelatedBehavior#NEUTRAL}
	 * if every join variable is guaranteed to be bound in both inputs.
	 */
	public static DuplicateRelatedBehavior getDuplicateRelatedBehaviorForLeftOuterJoin( final ExpectedVariables[] inputVars ) {
		final Set<Var> joinVars = ExpectedVariablesUtils.intersectionOfAllVariables(inputVars);
		final Set<Var> certainVarsInBothInputs = ExpectedVariablesUtils.intersectionOfCertainVariables(inputVars);

		if ( certainVarsInBothInputs.containsAll(joinVars) ) {
			return DuplicateRelatedBehavior.NEUTRAL;
		}

		return DuplicateRelatedBehavior.DUPLICATES_POSSIBLE;
	}

	/**
	 * Returns the duplicate-related behavior of the given SPARQL request.
	 * <p>
	 * Returns {@link DuplicateRelatedBehavior#NEUTRAL} if:
	 * <ul>
	 *   <li>The request requires distinct results, or</li>
	 *   <li>The query pattern is a basic graph pattern without blank nodes
	 *       and the request has no projection variables.</li>
	 * </ul>
	 * Returns {@link DuplicateRelatedBehavior#DUPLICATES_POSSIBLE} otherwise.
	 */
	public static DuplicateRelatedBehavior getSPARQLRequestDuplicateRelatedBehavior( final SPARQLRequest req ) {
		if ( req.getDistinctRequired() )
			return DuplicateRelatedBehavior.NEUTRAL;

		final SPARQLGraphPattern queryPattern = req.getQueryPattern();
		if ( queryPattern instanceof BGP bgp ) {
			boolean hasBlankNodes = false;
			for ( final TriplePattern tp : bgp.getTriplePatterns() ) {
				if ( containsBlankNodes(tp) ) {
					hasBlankNodes = true;
					break;
				}
			}

			if ( ! hasBlankNodes && req.getProjectionVars().isEmpty() )
				return DuplicateRelatedBehavior.NEUTRAL;
		}

		return DuplicateRelatedBehavior.DUPLICATES_POSSIBLE;
	}

	/**
	 * Checks if the given triple pattern contains any blank nodes.
	 */
	public static boolean containsBlankNodes( final TriplePattern tp ) {
		return tp.asJenaTriple().getSubject().isBlank() || tp.asJenaTriple().getPredicate().isBlank() || tp.asJenaTriple().getObject().isBlank();
	}

}
