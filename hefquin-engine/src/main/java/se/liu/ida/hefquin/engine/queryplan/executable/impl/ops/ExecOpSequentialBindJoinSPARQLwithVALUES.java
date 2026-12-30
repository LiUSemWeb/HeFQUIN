package se.liu.ida.hefquin.engine.queryplan.executable.impl.ops;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

import org.apache.jena.sparql.core.Var;
import org.apache.jena.sparql.engine.binding.Binding;
import org.apache.jena.sparql.syntax.Element;
import org.apache.jena.sparql.syntax.ElementData;
import org.apache.jena.sparql.syntax.ElementGroup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import se.liu.ida.hefquin.base.data.SolutionMapping;
import se.liu.ida.hefquin.base.query.ExpectedVariables;
import se.liu.ida.hefquin.base.query.SPARQLGraphPattern;
import se.liu.ida.hefquin.base.query.impl.GenericSPARQLGraphPatternImpl1;
import se.liu.ida.hefquin.base.query.utils.QueryPatternUtils;
import se.liu.ida.hefquin.engine.queryplan.executable.ExecOpExecutionException;
import se.liu.ida.hefquin.engine.queryplan.executable.NullaryExecutableOp;
import se.liu.ida.hefquin.engine.queryplan.info.QueryPlanningInfo;
import se.liu.ida.hefquin.federation.access.SPARQLRequest;
import se.liu.ida.hefquin.federation.access.impl.req.SPARQLRequestImpl;
import se.liu.ida.hefquin.federation.members.SPARQLEndpoint;

/**
 * Implementation of the sequential, batch-based bind-join algorithm that uses
 * a VALUES clause to capture the potential join partners that are sent to the
 * federation member.
 *
 * For more details about the actual implementation of the algorithm, and its
 * extra capabilities, refer to {@link BaseForExecOpSequentialBindJoin}.
 */
public class ExecOpSequentialBindJoinSPARQLwithVALUES
		extends BaseForExecOpSequentialBindJoinSPARQL
{
	private static final Logger log = LoggerFactory.getLogger( ExecOpSequentialBindJoinSPARQLwithVALUES.class );
	protected final Element pattern;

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
	public ExecOpSequentialBindJoinSPARQLwithVALUES(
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
			"Initialized ExecOpSequentialBindJoinSPARQLwithVALUES for endpoint {} (patternType={}, batchSize={}, outerJoin={})",
			fm,
			pattern.getClass().getSimpleName(),
			batchSize,
			useOuterJoinSemantics );
	}

	@Override
	protected NullaryExecutableOp createExecutableReqOp( final Set<Binding> solMaps ) {
		log.debug( "Creating SPARQL request with {} bindings for endpoint {}", solMaps.size(), fm );
		return createExecutableReqOp(solMaps, pattern, fm, this.mayReduce);
	}

	public static NullaryExecutableOp createExecutableReqOp( final Set<Binding> solMaps,
	                                                         final Element pattern,
	                                                         final SPARQLEndpoint fm,
	                                                         final boolean mayReduce ) {
		final SPARQLRequest request = createRequest(solMaps, pattern, mayReduce);
		return new ExecOpRequestSPARQL<>(request, fm, mayReduce, false, null);
	}

	public static SPARQLRequest createRequest( final Iterable<SolutionMapping> solMaps,
	                                           final Element pattern,
	                                           final boolean mayReduce ) {
		final Element valuesClause = createValuesClause(solMaps);
		return createRequest(valuesClause, pattern, mayReduce);
	}

	public static SPARQLRequest createRequest( final Set<Binding> solMaps,
	                                           final Element pattern,
	                                           final boolean mayReduce ) {
		// Create the VALUES clause.
		log.debug( "Creating VALUES clause for {} bindings", solMaps.size() );
		final Element valuesClause = createValuesClause(solMaps);

		return createRequest(valuesClause, pattern, mayReduce);
	}

	public static SPARQLRequest createRequest( final Element valuesClause,
	                                           final Element pattern,
	                                           final boolean mayReduce ) {
		// Combine the VALUES clause with the graph pattern of this operator.
		final ElementGroup group = new ElementGroup();
		group.addElement( valuesClause );
		group.addElement( pattern );

		// Create the request using the combined pattern.
		return new SPARQLRequestImpl( new GenericSPARQLGraphPatternImpl1(group), null, null, mayReduce );
	}

	public static Element createValuesClause( final Iterable<SolutionMapping> solMaps ) {
		// Collect the variables bound by the given solution mappings
		// (which are guaranteed to be all join variables).
		final Set<Var> joinVars = new HashSet<>();
		final List<Binding> jenaSolMaps = new ArrayList<>();
		for ( final SolutionMapping sm : solMaps ) {
			final Binding b = sm.asJenaBinding();

			final Iterator<Var> it = b.vars();
			while ( it.hasNext() ) {
				joinVars.add( it.next() );
			}

			jenaSolMaps.add(b);
		}

		log.debug("Constructed VALUES clause with {} join variables and {} bindings", joinVars.size(), jenaSolMaps.size());

		// Create the VALUES clause.
		return new ElementData( new ArrayList<>(joinVars), jenaSolMaps );
	}

	public static Element createValuesClause( final Set<Binding> solMaps ) {
		// Collect the variables bound by the given solution mappings
		// (which are guaranteed to be all join variables).
		final Set<Var> joinVars = new HashSet<>();
		for ( final Binding b : solMaps ) {
			final Iterator<Var> it = b.vars();
			while ( it.hasNext() ) {
				joinVars.add( it.next() );
			}
		}

		log.debug("Constructed VALUES clause with {} join variables and {} bindings", joinVars.size(), solMaps.size());

		// Create the VALUES clause.
		return new ElementData( new ArrayList<>(joinVars), new ArrayList<>(solMaps) );
	}

}
