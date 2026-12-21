package se.liu.ida.hefquin.engine.queryplan.executable.impl.ops;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import se.liu.ida.hefquin.base.data.SolutionMapping;
import se.liu.ida.hefquin.engine.federation.access.utils.FederationAccessUtilsExt;
import se.liu.ida.hefquin.engine.queryplan.executable.ExecOpExecutionException;
import se.liu.ida.hefquin.engine.queryplan.executable.IntermediateResultElementSink;
import se.liu.ida.hefquin.engine.queryplan.executable.impl.ExecutableOperatorStatsImpl;
import se.liu.ida.hefquin.engine.queryplan.info.QueryPlanningInfo;
import se.liu.ida.hefquin.engine.queryproc.QueryProcContextExt;
import se.liu.ida.hefquin.federation.FederationMember;
import se.liu.ida.hefquin.federation.access.DataRetrievalRequest;
import se.liu.ida.hefquin.federation.access.FederationAccessException;
import se.liu.ida.hefquin.federation.access.SolMapsResponse;
import se.liu.ida.hefquin.federation.access.UnsupportedOperationDueToRetrievalError;

public class ExecOpRequestSPARQL<ReqType extends DataRetrievalRequest,
                                 MemberType extends FederationMember>
                extends BaseForExecOpRequest<ReqType,MemberType>
{
	private static final Logger log = LoggerFactory.getLogger( ExecOpRequestSPARQL.class );
	private long timeAfterResponse = 0L;
	private long solMapsRetrieved = 0L;
	private long numberOfOutputMappingsProduced = 0L;

	public ExecOpRequestSPARQL( final ReqType req,
	                            final MemberType fm,
	                            final boolean mayReduce,
	                            final boolean collectExceptions,
	                            final QueryPlanningInfo qpInfo ) {
		super(req, fm, mayReduce, collectExceptions, qpInfo);

		log.debug( "Initialized ExecOpRequestSPARQL for {}", fm );
	}

	@Override
	protected final void _execute( final IntermediateResultElementSink sink,
	                               final QueryProcContextExt ctx )
		throws ExecOpExecutionException
	{
		log.debug( "Starting SPARQL request execution for {}", fm );

		final SolMapsResponse response;
		try {
			response = FederationAccessUtilsExt.performRequest(ctx.getFederationAccessMgr(), ctx.ignoreRetrievalCache(), req, fm);
		}
		catch ( final FederationAccessException e ) {
			throw new ExecOpExecutionException( e.getMessage(), e, this );
		}

		timeAfterResponse = System.currentTimeMillis();

		if ( response.isDefective() ) {
			throw new ExecOpExecutionException( response.getException().getMessage(),
			                                    response.getException(),
			                                    this );
		}

		if ( response.isError() ) {
			final String msg = "Requesting the execution of a query at the " +
					"server with the service URI " + fm.getServiceURI() +
					" resulted in an error with error code " +
					response.getErrorStatusCode() + " and the " +
					"following message: " + response.getErrorDescription();
			throw new ExecOpExecutionException(msg, this);
		}

		try {
			solMapsRetrieved = response.getSize();
		}
		catch ( final UnsupportedOperationDueToRetrievalError e ) {
			throw new IllegalStateException("We should not end up here.", e);
		}

		process(response, sink);

		log.debug(
			"Completed SPARQL request execution for {}: solMaps={}, outputMappings={}",
			fm,
			solMapsRetrieved,
			numberOfOutputMappingsProduced );
	}

	protected void process( final SolMapsResponse response,
	                        final IntermediateResultElementSink sink )
			throws ExecOpExecutionException
	{
		final Iterable<SolutionMapping> solutionMappings;
		try {
			solutionMappings = response.getResponseData();
		}
		catch ( final UnsupportedOperationDueToRetrievalError e ) {
			throw new IllegalStateException("We should not end up here.", e);
		}

		final int cnt = sink.send(solutionMappings);
		numberOfOutputMappingsProduced += cnt;
	}

	@Override
	public void resetStats() {
		super.resetStats();
		timeAfterResponse = 0L;
		solMapsRetrieved = 0L;
		numberOfOutputMappingsProduced = 0L;
	}

	protected ExecutableOperatorStatsImpl createStats() {
		final ExecutableOperatorStatsImpl s = super.createStats();
		s.put( "requestExecTime",                Long.valueOf( timeAtExecEnd - timeAfterResponse ) );
		s.put( "responseProcTime",               Long.valueOf( timeAfterResponse - timeAtExecStart ) );
		s.put( "solMapsRetrieved",               Long.valueOf( solMapsRetrieved ) );
		s.put( "numberOfOutputMappingsProduced", Long.valueOf( numberOfOutputMappingsProduced ) );
		return s;
	}
}
