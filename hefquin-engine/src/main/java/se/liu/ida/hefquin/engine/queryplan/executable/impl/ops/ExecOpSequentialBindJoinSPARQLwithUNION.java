package se.liu.ida.hefquin.engine.queryplan.executable.impl.ops;

import java.util.HashSet;
import java.util.Set;

import org.apache.jena.sparql.core.Var;
import org.apache.jena.sparql.engine.binding.Binding;
import org.apache.jena.sparql.expr.E_Equals;
import org.apache.jena.sparql.expr.E_LogicalAnd;
import org.apache.jena.sparql.expr.Expr;
import org.apache.jena.sparql.expr.ExprVar;
import org.apache.jena.sparql.expr.NodeValue;
import org.apache.jena.sparql.syntax.Element;
import org.apache.jena.sparql.syntax.ElementFilter;
import org.apache.jena.sparql.syntax.ElementGroup;
import org.apache.jena.sparql.syntax.ElementUnion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import se.liu.ida.hefquin.base.data.SolutionMapping;
import se.liu.ida.hefquin.base.query.ExpectedVariables;
import se.liu.ida.hefquin.base.query.SPARQLGraphPattern;
import se.liu.ida.hefquin.base.query.impl.GenericSPARQLGraphPatternImpl1;
import se.liu.ida.hefquin.base.query.utils.ExpectedVariablesUtils;
import se.liu.ida.hefquin.base.query.utils.QueryPatternUtils;
import se.liu.ida.hefquin.engine.queryplan.executable.ExecOpExecutionException;
import se.liu.ida.hefquin.engine.queryplan.executable.NullaryExecutableOp;
import se.liu.ida.hefquin.engine.queryplan.info.QueryPlanningInfo;
import se.liu.ida.hefquin.federation.access.SPARQLRequest;
import se.liu.ida.hefquin.federation.access.impl.req.SPARQLRequestImpl;
import se.liu.ida.hefquin.federation.members.SPARQLEndpoint;

/**
 * Implementation of the sequential, batch-based bind-join algorithm
 * that uses UNION clauses with FILTERs inside.
 *
 * For more details about the actual implementation of the algorithm, and its
 * extra capabilities, refer to {@link BaseForExecOpSequentialBindJoin}.
 */
public class ExecOpSequentialBindJoinSPARQLwithUNION
		extends BaseForExecOpSequentialBindJoinSPARQL
{
	private static final Logger log = LoggerFactory.getLogger( ExecOpSequentialBindJoinSPARQLwithUNION.class );
	protected final Element pattern;
	protected final Set<Var> allVarsInQuery;

	/**
	 * @param query - the graph pattern to be evaluated (in a bind-join
	 *          manner) at the federation member given as 'fm'
	 *
	 * @param fm - the federation member targeted by this operator
	 *
	 * @param inputVars - the variables to be expected in the solution
	 *          mappings that will be pushed as input to this operator
	 *
	 * @param useOuterJoinSemantics - <code>true</code> if the 'query' is to
	 *          be evaluated under outer-join semantics; <code>false</code>
	 *          for inner-join semantics
	 *
	 * @param batchSize - the number of solution mappings to be included in
	 *          each bind-join request; this value must not be smaller than
	 *          {@link #minimumRequestBlockSize}
	 *
	 * @param collectExceptions - <code>true</code> if this operator has to
	 *          collect exceptions (which is handled entirely by one of the
	 *          super classes); <code>false</code> if the operator should
	 *          immediately throw every {@link ExecOpExecutionException}
	 *
	 * @param qpInfo - the {@link QueryPlanningInfo} object that was
	 *          populated for a physical plan whose root operator was
	 *          the physical operator for which this executable operator
	 *          was created
	 */
	public ExecOpSequentialBindJoinSPARQLwithUNION(
			final SPARQLGraphPattern query,
			final SPARQLEndpoint fm,
			final ExpectedVariables inputVars,
			final boolean useOuterJoinSemantics,
			final boolean mayReduce,
			final int batchSize,
			final boolean collectExceptions,
			final QueryPlanningInfo qpInfo ) {
		super(query, fm, inputVars, useOuterJoinSemantics, mayReduce, batchSize, collectExceptions, qpInfo);

		pattern = QueryPatternUtils.convertToJenaElement(query);

		log.debug(
			"Initialized ExecOpSequentialBindJoinSPARQLwithUNION for endpoint {} (patternType={}, batchSize={}, outerJoin={})",
			fm,
			pattern.getClass().getSimpleName(),
			batchSize,
			useOuterJoinSemantics );

		allVarsInQuery = ExpectedVariablesUtils.unionOfAllVariables(varsInQuery);
	}

	@Override
	protected NullaryExecutableOp createExecutableReqOp( final Set<Binding> solMaps ) {
		log.debug( "Creating SPARQL request with {} bindings for endpoint {}", solMaps.size(), fm );
		final SPARQLRequest request = createRequest(solMaps, pattern, allVarsInQuery, mayReduce);
		return new ExecOpRequestSPARQL<>(request, fm, this.mayReduce, false, null);
	}

	public static SPARQLRequest createRequest( final Iterable<SolutionMapping> solMaps,
	                                           final Element pattern,
	                                           final ExpectedVariables expVarsInQuery,
	                                           final boolean mayReduce ) {
		final Set<Var> varsInQuery = ExpectedVariablesUtils.unionOfAllVariables(expVarsInQuery);
		final Element elmt = _createUnion(solMaps, pattern, varsInQuery);
		return new SPARQLRequestImpl( new GenericSPARQLGraphPatternImpl1(elmt), null, null, mayReduce );
	}

	public static SPARQLRequest createRequest( final Set<Binding> solMaps,
	                                           final Element pattern,
	                                           final Set<Var> varsInQuery,
	                                           final boolean mayReduce ) {
		log.debug( "Building SPARQL UNION request for {} solution mappings", solMaps.size() );
		final Element elmt = createUnion(solMaps, pattern, varsInQuery);
		log.debug( "Constructed SPARQL UNION request for {} bindings", solMaps.size() );
		return new SPARQLRequestImpl( new GenericSPARQLGraphPatternImpl1(elmt), null, null, mayReduce );
	}

	public static Element _createUnion( final Iterable<SolutionMapping> solMaps,
	                                   final Element pattern,
	                                   final Set<Var> varsInQuery ) {
		final Set<Expr> conjunctions = new HashSet<>();
		for ( final SolutionMapping solmap : solMaps ) {
			final Binding sm = solmap.asJenaBinding();

			Expr conjunction = null;
			for ( final Var v : varsInQuery ) {
				if ( sm.contains(v) ) {
					final NodeValue nv = NodeValue.makeNode( sm.get(v) );
					final Expr expr = new E_Equals( new ExprVar(v), nv );

					if ( conjunction == null )
						conjunction = expr;
					else
						conjunction = new E_LogicalAnd(conjunction, expr);
				}
			}

			assert conjunction != null;

			conjunctions.add(conjunction);
		}

		return createUnion(conjunctions, pattern, varsInQuery);
	}

	public static Element createUnion( final Iterable<Binding> solMaps,
	                                   final Element pattern,
	                                   final Set<Var> varsInQuery ) {
		final Set<Expr> conjunctions = new HashSet<>();
		for ( final Binding sm : solMaps ) {
			Expr conjunction = null;
			for ( final Var v : varsInQuery ) {
				if ( sm.contains(v) ) {
					final NodeValue nv = NodeValue.makeNode( sm.get(v) );
					final Expr expr = new E_Equals( new ExprVar(v), nv );

					if ( conjunction == null )
						conjunction = expr;
					else
						conjunction = new E_LogicalAnd(conjunction, expr);
				}
			}

			assert conjunction != null;

			conjunctions.add(conjunction);
		}

		return createUnion(conjunctions, pattern, varsInQuery);
	}

	public static Element createUnion( final Set<Expr> conjunctions,
	                                   final Element pattern,
	                                   final Set<Var> varsInQuery ) {
		if ( conjunctions.size() == 1 ) {
			final Expr conjunction = conjunctions.iterator().next();

			final ElementGroup group = new ElementGroup();
			group.addElement( pattern );
			group.addElement( new ElementFilter(conjunction) );

			return group;
		}

		final ElementUnion union = new ElementUnion();
		for ( final Expr conjunction : conjunctions ) {
			final ElementGroup group = new ElementGroup();
			group.addElement( pattern );
			group.addElement( new ElementFilter(conjunction) );

			union.addElement(group);
		}

		return union;
	}

}
