package se.liu.ida.hefquin.engine.queryplan.utils;

import java.util.Set;

import org.apache.jena.graph.Triple;
import org.apache.jena.sparql.core.TriplePath;
import org.apache.jena.sparql.core.Var;
import org.apache.jena.sparql.syntax.Element;
import org.apache.jena.sparql.syntax.ElementFilter;
import org.apache.jena.sparql.syntax.ElementGroup;
import org.apache.jena.sparql.syntax.ElementPathBlock;
import org.apache.jena.sparql.syntax.ElementTriplesBlock;

import se.liu.ida.hefquin.base.query.BGP;
import se.liu.ida.hefquin.base.query.ExpectedVariables;
import se.liu.ida.hefquin.base.query.SPARQLGraphPattern;
import se.liu.ida.hefquin.base.query.TriplePattern;
import se.liu.ida.hefquin.base.query.utils.ExpectedVariablesUtils;
import se.liu.ida.hefquin.base.query.utils.QueryPatternUtils;
import se.liu.ida.hefquin.engine.queryplan.physical.PhysicalOperator.DuplicateRelatedBehavior;
import se.liu.ida.hefquin.federation.access.SPARQLRequest;

public class PhysicalOpUtils
{

	/**
	 * A left join can only be {@link DuplicateRelatedBehavior#NEUTRAL}
	 * if every join variable is guaranteed to be bound in both inputs.
	 */
	public static DuplicateRelatedBehavior getDuplicateRelatedBehaviorForLeftOuterJoin( final ExpectedVariables leftInputVars, final ExpectedVariables rightInputVars ) {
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

		if ( req.getProjectionVars() == null && isDuplicateFreePattern(req.getQueryPattern()) )
			return DuplicateRelatedBehavior.NEUTRAL;

		return DuplicateRelatedBehavior.DUPLICATES_POSSIBLE;
	}

	/**
	 * Checks whether the given SPARQL graph pattern is guaranteed to produce
	 * duplicate-free solutions. A {@link BGP} is considered duplicate-free if
	 * none of its triple patterns contain blank nodes. Other graph patterns are
	 * converted to Jena elements and checked by {@link #isDuplicateFreeElement(Element)}.
	 */
	protected static boolean isDuplicateFreePattern( final SPARQLGraphPattern pattern ) {
		if ( pattern instanceof BGP bgp ) {
			for ( final TriplePattern tp : bgp.getTriplePatterns() ) {
				if ( containsBlankNodes(tp.asJenaTriple()) )
					return false;
			}
			return true;
		}
		return isDuplicateFreeElement(QueryPatternUtils.convertToJenaElement(pattern));
	}

	/**
	 * Checks whether the given Jena graph pattern is guaranteed to produce
	 * duplicate-free solutions. Groups are duplicate-free if all their elements
	 * are duplicate-free. Filters are considered duplicate-free. {@link ElementTriplesBlock}
	 * and {@link ElementPathBlock} are considered duplicate-free if they contain no
	 * blank nodes. Other unsupported graph pattern elements are not considered
	 * duplicate-free.
	 */
	protected static boolean isDuplicateFreeElement( final Element element ) {
		if ( element instanceof ElementGroup group ) {
			for ( final Element e : group.getElements() ) {
				if ( ! isDuplicateFreeElement(e) )
					return false;
			}
			return true;
		}

		if ( element instanceof ElementFilter )
			return true;

		if ( element instanceof ElementTriplesBlock block ) {
			for ( final Triple t : block.getPattern().getList() ) {
				if ( containsBlankNodes(t) )
					return false;
			}
			return true;
		}

		if ( element instanceof ElementPathBlock block ) {
			for ( final TriplePath tp : block.getPattern().getList() ) {
				if ( ! tp.isTriple() || containsBlankNodes(tp.asTriple()) )
					return false;
			}
			return true;
		}

		return false;
	}

	/**
	 * Checks if the given triple contains any blank nodes.
	 */
	public static boolean containsBlankNodes( final Triple triple ) {
		final Node s = triple.getSubject();
		final Node p = triple.getPredicate();
		final Node o = triple.getObject();

		if ( s.isBlank() || p.isBlank() ||o.isBlank() )
			return false;

		if ( s.isTripleTerm() && containsBlankNodes(s.getTriple()) )
			return false;

		if ( o.isTripleTerm() && containsBlankNodes(o.getTriple()) )
			return false;

		return true;
	}

}
