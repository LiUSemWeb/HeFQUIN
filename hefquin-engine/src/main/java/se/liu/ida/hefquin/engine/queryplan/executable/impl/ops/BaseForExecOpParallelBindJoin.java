package se.liu.ida.hefquin.engine.queryplan.executable.impl.ops;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Vector;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

import org.apache.jena.sparql.core.Var;
import org.apache.jena.sparql.engine.binding.Binding;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import se.liu.ida.hefquin.base.data.SolutionMapping;
import se.liu.ida.hefquin.base.data.impl.SolutionMappingImpl;
import se.liu.ida.hefquin.base.data.utils.SolutionMappingUtils;
import se.liu.ida.hefquin.base.datastructures.SolutionMappingsIndex;
import se.liu.ida.hefquin.base.datastructures.SolutionMappingsIndexFactory;
import se.liu.ida.hefquin.base.query.ExpectedVariables;
import se.liu.ida.hefquin.base.query.Query;
import se.liu.ida.hefquin.base.query.utils.ExpectedVariablesUtils;
import se.liu.ida.hefquin.engine.queryplan.executable.ExecOpExecutionException;
import se.liu.ida.hefquin.engine.queryplan.executable.ExecutableOperatorStats;
import se.liu.ida.hefquin.engine.queryplan.executable.IntermediateResultElementSink;
import se.liu.ida.hefquin.engine.queryplan.executable.NullaryExecutableOp;
import se.liu.ida.hefquin.engine.queryplan.executable.impl.CollectingIntermediateResultElementSink;
import se.liu.ida.hefquin.engine.queryplan.executable.impl.ExecutableOperatorStatsImpl;
import se.liu.ida.hefquin.engine.queryplan.info.QueryPlanningInfo;
import se.liu.ida.hefquin.engine.queryproc.QueryProcContextExt;
import se.liu.ida.hefquin.federation.FederationMember;
import se.liu.ida.hefquin.federation.access.DataRetrievalRequest;
import se.liu.ida.hefquin.federation.access.DataRetrievalResponse;
import se.liu.ida.hefquin.federation.access.UnsupportedOperationDueToRetrievalError;

/**
 * A generic implementation of a batch-based bind-join algorithm that issues
 * the bind-join requests without blocking, handling the processing of their
 * responses in parallel (in the threads that the federation access manager
 * uses to perform the requests).
 * <p>
 * The implementation is generic in the sense that it works with any form of
 * bind-join requests. Each concrete implementation that extends this base
 * class needs to implement the {@link #createRequest(Iterable)} method to
 * create the requests that are specific to that concrete implementation.
 * <p>
 * The algorithm works as follows: For every sequence of solution mappings
 * from the input, the algorithm populates an index (see {@link #solMapsForBatches})
 * of versions of the input solution mappings that are restricted to the
 * join variables and that will be used later to create the batches for
 * bind-join requests. Each such restricted solution mapping in the index
 * is associated with the input solution mapping(s) that it covers (see
 * {@link RestrictedSolMapWithInputSolMaps}). Thereafter, the restricted
 * solution mappings from the index are divided into batches of a fixed
 * size (see {@link #batchSize}). These batches are used to create bind-join
 * requests, one per batch. The response to such a request is the subset of
 * the solutions for the query/pattern of this operator that are join partners
 * for at least one of the solutions that were used for creating the request.
 * Each of the requests is issued using the asynchronous functionality of the
 * federation access manager, which results in a {@link CompletableFuture}.
 * The algorithm connects this future to a {@link MyResponseProcessor} to
 * process the response once it arrives (joining the solution mappings from
 * the response with the solution mappings covered by the corresponding batch).
 * All these futures are collected such that the algorithm can wait for their
 * completion after the child operator has stopped producing input for this
 * operator.
 * <p>
 * At the point when the restricted solution mappings from the index are
 * divided into batches, some of the restricted solution mappings may be
 * left over (i.e., they not make another complete batch); these are kept
 * in the index until the next sequence of input solution mappings arrives
 * or the operator is signaled that it can conclude its execution (because
 * the child operator has stopped producing input for this operator), in
 * which case all remaining restricted solution mappings are used to form
 * a last batch that may not be full.
 * <p>
 * This implementation is capable of separating out each input solution mapping
 * that assigns a blank node to any of the join variables. Then, such solution
 * mappings are not even considered when creating the requests because they
 * cannot have any join partners in the results obtained from the federation
 * member. Of course, in case the algorithm is used with outer-join semantics,
 * these solution mappings are still returned to the output (without joining
 * them with anything).
 * <p>
 * Another feature of this implementation is that, when restricting an input
 * solution mapping, it checks whether the resulting restricted solution
 * mapping is contained in an earlier-created restricted solution mapping
 * or contained by an earlier-created restricted solution mapping. If this
 * is the case (which may happen only for joins in which some of the join
 * variables are only possible input variables, not certain ones), the
 * restricted solution mappings are merged into the most general one.
 * This can lead to fewer batches and, thus, fewer bind-join requests.
 * <p>
 * Yet another feature of this implementation is that it switches into a
 * full-retrieval mode as soon as there is an input solution mapping that
 * does not have a binding for any of the join variables (which may happen
 * only in cases in which none of the join variables is a certain variable).
 * Such an input solution mapping is compatible with (and, thus, can be joined
 * with) every solution mapping that the federation member has for the query /
 * pattern of this bind-join operator. Therefore, when switching into
 * full-retrieval mode, this implementation performs a request to retrieve
 * the complete set of all these solution mappings and, then, uses this set to
 * find join partners for the current and the future batches of input solution
 * mappings (because, with the complete set available locally, there is no need
 * anymore to issue further bind-join requests). This capability relies on the
 * {@link #createExecutableReqOpForAll()} method that needs to be provided by
 * each concrete implementation that extends this base class.
 */
public abstract class BaseForExecOpParallelBindJoin<
                                       QueryType extends Query,
                                       MemberType extends FederationMember,
                                       ReqType extends DataRetrievalRequest,
                                       RespType extends DataRetrievalResponse<?>>
           extends BaseForUnaryExecOpWithCollectedInput
{
	private static final Logger log = LoggerFactory.getLogger( BaseForExecOpParallelBindJoin.class );

	protected final QueryType query;
	protected final MemberType fm;

	protected final boolean useOuterJoinSemantics;

	protected final ExpectedVariables varsInQuery;
	protected final ExpectedVariables inputVars;
	protected final Set<Var> allJoinVars;
	protected final Set<Var> certainJoinVars;
	protected final boolean allJoinVarsAreCertain;

	/**
	 * The number of solution mappings that this operator
	 * uses for each of the bind join requests.
	 */
	protected final int batchSize;

	/**
	 * This index contains {@link SolutionMapping} objects of type
	 * {@link RestrictedSolMapWithInputSolMaps}. These are versions
	 * of the input solution mappings that are restricted to the join
	 * variables. They are meant to be used for creating the batches
	 * for the bind-join requests that are currently being prepared.
	 * Within each such {@link RestrictedSolMapWithInputSolMaps} we
	 * collect the input solution mappings for which the request
	 * that contains this {@link RestrictedSolMapWithInputSolMaps}
	 * will retrieve join partners (if there are any).
	 * <p>
	 * Instead of simply using a set, we use an index for collecting
	 * these restricted solution mappings because that makes it more
	 * efficient to find earlier-created restricted solution mappings
	 * that are contained in the current one or contain the current
	 * one, which may be the case if {@link #allJoinVarsAreCertain}
	 * is {@code false} and, in this case, is used to merge such
	 * restricted solution mappings, and this can lead to fewer
	 * batches / bind-join requests.
	 */
	protected final SolutionMappingsIndex solMapsForBatches;

	/**
	 * Used to collect the completable futures created for processing the
	 * batch requests and their responses.
	 */
	protected final List<CompletableFuture<?>> futures = new ArrayList<>();

	/**
	 * In case that this operator had to switch to full-retrieval mode,
	 * this one contains all solution mappings retrieved for the query
	 * of this operator.
	 */
	protected SolutionMappingsIndex fullResult = null;

	// statistics
	private AtomicLong numberOfOutputMappingsProduced = new AtomicLong(0L);
	protected int numberOfRequestsIssued = 0;
	private AtomicLong numberOfRequestsCompletedSuccessfully = new AtomicLong(0L);
	private AtomicLong numberOfRequestsCompletedWithException = new AtomicLong(0L);
	private AtomicLong numberOfRequestsCompletedWithError = new AtomicLong(0L);
	protected List<Long> requestDurationsInMS = new Vector<>(); // Vector is thread safe
	protected List<Integer> numOfSolMapsRetrievedPerReq = new Vector<>();
	protected ExecutableOperatorStats statsOfFullRetrievalReqOp = null;

	/**
	 * @param query - the graph pattern (or other kind of query) to be
	 *          evaluated (in a bind-join manner) at the federation member
	 *          given as 'fm'
	 *
	 * @param varsInQuery - the variables to be expected in solution
	 *                      mappings produced for the 'query'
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
	 *          each bind-join request
	 *
	 * @param collectExceptions - <code>true</code> if this operator has to
	 *          collect exceptions (which is handled entirely by one of the
	 *          super classes); <code>false</code> if the operator should
	 *          immediately throw every {@link ExecOpExecutionException}
	 */
	public BaseForExecOpParallelBindJoin(
			final QueryType query,
			final ExpectedVariables varsInQuery,
			final MemberType fm,
			final ExpectedVariables inputVars,
			final boolean useOuterJoinSemantics,
			final boolean mayReduce,
			final int batchSize,
			final boolean collectExceptions,
			final QueryPlanningInfo qpInfo ) {
		super(mayReduce, batchSize, collectExceptions, qpInfo);

		assert query != null;
		assert fm != null;
		assert varsInQuery != null;
		assert batchSize > 0;

		this.query = query;
		this.varsInQuery = varsInQuery;
		this.fm = fm;
		this.inputVars = inputVars;
		this.useOuterJoinSemantics = useOuterJoinSemantics;
		this.batchSize = batchSize;

		// Determine the join variables.
		allJoinVars = ExpectedVariablesUtils.intersectionOfAllVariables(varsInQuery, inputVars);
		certainJoinVars = ExpectedVariablesUtils.intersectionOfCertainVariables(varsInQuery, inputVars);
		allJoinVarsAreCertain = ( certainJoinVars.size() == allJoinVars.size() );

		// Set up the 'solMapsForBatches' index.
		solMapsForBatches = SolutionMappingsIndexFactory.create( certainJoinVars,
		                                                         allJoinVarsAreCertain,
		                                                         false ); 

		log.info( "Initialized ParallelBindJoin operator for endpoint {} with batchSize={}, outerJoinSemantics={}, joinVars={}, allJoinVarsCertain={}",
		          fm,
		          batchSize,
		          useOuterJoinSemantics,
		          varsInQuery,
		          allJoinVarsAreCertain );
	}

	@Override
	protected void _processCollectedInput( final List<SolutionMapping> inputSolMaps,
	                                       final IntermediateResultElementSink sink,
	                                       final QueryProcContextExt ctx )
			 throws ExecOpExecutionException
	{
		// Iterate over the given input solution mappings to populate the
		// 'solMapsForBatches' index such that this index contains versions
		// of the input solution mappings that are restricted to the join
		// variables and that will be used later to create the batches for
		// bind-join requests. Each such restricted solution mapping in the
		// index is associated with the input solution mapping(s) that it
		// covers. The iteration also handles those input solution mappings
		// that do not go into a batch (which would be the ones that have a
		// blank node for one of the join variables and, thus, cannot have
		// join partners). Additionally, if an input solution mapping does
		// not contain any of the join variables (and, thus, can be joined
		// with every solution for the query of this operator), we switch
		// into full-retrieval mode.
		for ( final SolutionMapping sm : inputSolMaps ) {
			// Check whether we had to switch into full-retrieval mode (which
			// may have happened either while processing one of the previous
			// input solution mappings in this loop or already during an
			// earlier call of this '_processCollectedInput' method).
			if ( fullResult != null ) {
				// If we had to switch into full-retrieval mode, then we
				// can find the join partners for the current input solution
				// mapping within the full result that we had to retrieve.
				joinInFullRetrievalMode(sm, sink);
			}
			else {
				// Otherwise, we integrate the current input solution into
				// the batches for bind-join requests that we are building
				// up.
				processForBatching(sm, sink, ctx);
			}
		}

		// If we had to switch into full-retrieval mode, we can stop here.
		if ( fullResult != null ) return;

		// If we do not have enough (restricted) solution mappings to create
		// at least one full batch for a bind-join request, we can stop for
		// now; more input solution mappings may arrive later, in which case
		// this method is called again. Otherwise, the '_concludeExecution'
		// method will pick up the (restricted) solution mappings and create
		// a final batch that may not be full.
		final int numberOfAvailableSMsForBatches = solMapsForBatches.size();
		if ( numberOfAvailableSMsForBatches < batchSize ) return;

		// Set up counters and everything for the following loop which
		// iterates over the (restricted) solution mappings to create
		// batches and initiates the processing of these batches.
		final Iterator<SolutionMapping> it = solMapsForBatches.getAllSolutionMappings().iterator();
		SolutionMappingsIndex currentBatch = null;
		int numberOfSMsUsedForCurrentBatch = 0; // reset to 0 after every batch
		int numberOfRemainingSMsForBatches = numberOfAvailableSMsForBatches;

		while ( numberOfRemainingSMsForBatches >= batchSize ) {
			// If we are starting the next batch, create a new index for it.
			if ( numberOfSMsUsedForCurrentBatch == 0 ) {
				currentBatch = SolutionMappingsIndexFactory.create( certainJoinVars,
				                                                    allJoinVarsAreCertain,
				                                                    false );
			}

			// Add the next (restricted) solution mapping to the current batch.
			currentBatch.add( it.next() );

			// Adapt the counters.
			numberOfSMsUsedForCurrentBatch++;
			numberOfRemainingSMsForBatches--;

			// If the current batch is complete now, issue the bind-join
			// request for it and reset the counter to start the next batch
			// in the next iteration step of this loop (if any).
			if ( numberOfSMsUsedForCurrentBatch == batchSize ) {
				initiateProcessingOfBatch(currentBatch, sink, ctx);
				numberOfSMsUsedForCurrentBatch = 0;
			}
		}

		// If we still have some (restricted) solution mappings over (which
		// where not enough to make another complete batch), then we keep
		// these for the next call of this method; if this method is not
		// called again, then they will be handled by _concludeExecution.
		if ( numberOfRemainingSMsForBatches > 0 ) {
			// While it would be possible to simply remove all the other
			// restricted solution mappings (i.e., the ones used for the
			// batches created in the previous loop) from index, doing
			// so would mean an index search for each of them. As a more
			// efficient alternative, we simply clear the index and put
			// the remaining restricted solution mappings back into the
			// index. To this end, we have to temporarily collect them.

			// Collect the remaining restricted solution mappings into a list.
			final List<SolutionMapping> tmp = new ArrayList<>();
			while ( it.hasNext() ) {
				tmp.add( it.next() );
			}

			// Clear the index of restricted solution mappings and put
			// the remaining ones from the list back into the index.
			solMapsForBatches.clear();
			solMapsForBatches.addAll(tmp);
		}
	}

	/**
	 * Processes the given input solution mapping in preparation for creating
	 * the batches for the bind-join requests. The aim is to make sure that
	 * the {@link #solMapsForBatches} index contains a version of the input
	 * solution mapping that is restricted to the join variables, which will
	 * later be used in a bind-join request to retrieve the join partners for
	 * the input solution mapping. The method also handles the case that the
	 * given input solution mapping has a blank node for a join variable and,
	 * thus, cannot have join partners, as well as the case that the input
	 * solution mapping does not contain any of the join variables. In the
	 * latter case, the method switches into full-retrieval mode (performing
	 * a request to retrieve all solution mappings for the query of this
	 * operator and, then, joining these solution mappings with the given
	 * input solution mapping as well as with all earlier collected input
	 * solution mappings).
	 */
	protected void processForBatching( final SolutionMapping inputSolMap,
	                                   final IntermediateResultElementSink sink,
	                                   final QueryProcContextExt ctx )
			 throws ExecOpExecutionException
	{
		// First, we create a version of the given input solution mapping
		// that is restricted to the join variables; i.e., we project away
		// all bindings for variables that are not join variables.
		final RestrictedSolMapWithInputSolMaps restrInputSM =
				new RestrictedSolMapWithInputSolMaps(inputSolMap, allJoinVars);

		// If the restricted solution mapping is the empty mapping (which
		// means that the given input solution mapping does not contain
		// any of the join variables, and is possible only if none of the
		// join variables is a certain input variable), then the given
		// input solution mapping is compatible (and, thus, can be joined)
		// with every solution mapping that the federation member has for
		// the query/pattern of this bind-join operator. In this case, we
		// need to switch into full-retrieval mode.
		if ( restrInputSM.asJenaBinding().isEmpty() ) {
			switchToFullRetrievalMode(sink, ctx);
			solMapsForBatches.clear();
			joinInFullRetrievalMode(inputSolMap, sink);
			return;
		}

		// If the input solution mapping assigns any of the join variables
		// to a blank node, it cannot have join partners in the federation
		// member of this operator (because blank nodes that the federation
		// member may have are disjoint from blank nodes that we may have
		// obtained from somewhere else). In this case, we do not need to
		// proceed with this input solution mapping; but we have to send it
		// to the output if we are operating under outer-join semantics.
		if ( SolutionMappingUtils.containsBlankNodes(restrInputSM) ) {
			if ( useOuterJoinSemantics ) {
				numberOfOutputMappingsProduced.incrementAndGet();
				sink.send(inputSolMap);
			}

			return;
		}

		// At this point, we know that we may retrieve join partners for
		// the given input solution mapping. Therefore, we add it to the
		// currently-prepared batches. To this end, we need to distinguish
		// three cases regarding the restricted version of the given input
		// solution mapping:
		// i) We have seen the same restricted solution mapping before.
		// ii) The restricted version contains at least one of the other
		// restricted solution mappings that we have seen before (which
		// is possible only if allJoinVarsAreCertain == false).
		// iii) the restricted solution mapping is new (i.e., not seen
		// before) and does not contain any of the other restricted
		// solution mappings that we have seen before.

		// Let's determine which of these three cases we have.
		RestrictedSolMapWithInputSolMaps seen = null; // to be set in case i
		RestrictedSolMapWithInputSolMaps contained = null; // to be set in case ii
		final Iterable<SolutionMapping> jps = solMapsForBatches.getJoinPartners(restrInputSM);
		final Iterator<SolutionMapping> it = jps.iterator();
		while ( seen == null  &&  contained == null  &&  it.hasNext() ) {
			@SuppressWarnings("unchecked")
			final RestrictedSolMapWithInputSolMaps jp = (RestrictedSolMapWithInputSolMaps) it.next();

			if ( restrInputSM.sameSolMap(jp) ) {
				// We have case i.
				seen = jp;
			}
			else if ( ! allJoinVarsAreCertain && jp.includedIn(restrInputSM) ) {
				// We have case ii.
				contained = jp;
			}
		}

		// Now we handle the three cases, beginning with the first one.
		if ( seen != null ) {
			// If we have already seen the current restricted solution
			// mapping before, then we can simply add the given input
			// solution mapping to the collection of input solution
			// mappings associated with the restricted solution mapping.
			seen.addInputSolMap(inputSolMap);
			return;
		}

		// Now the second case.
		if ( contained != null ) {
			// If the current restricted solution mapping contains one of
			// the restricted solution mappings that we have seen before,
			// then the current one is covered by the contained one in the
			// sense that a bind-join request with the contained one will
			// retrieve all join partners for the current one. Therefore,
			// we can simply add the given input solution mapping to the
			// collection of input solution mappings associated with the
			// contained solution mapping.
			contained.addInputSolMap(inputSolMap);
			return;
		}

		// Now it remains to handle the third case.
		restrInputSM.addInputSolMap(inputSolMap);
		solMapsForBatches.add(restrInputSM);

		// Lastly, and still related to the third possible case, we check
		// whether any of the restricted solution mappings that we have seen
		// before contains the current one (which is possible only if some
		// of the join variables are only possible input variables). If so,
		// we can remove every such containing solution mapping and move the
		// input solution mappings associated with it into the collection of
		// input solution mappings associated with the current restricted
		// solution mapping. It is okay to do so because a bind-join request
		// with the current restricted solution mapping is guaranteed to also
		// retrieve the join partners for these moved input solution mappings.
		if ( ! allJoinVarsAreCertain ) {
			// Collect the restricted solution mappings that can be removed.
			Set<RestrictedSolMapWithInputSolMaps> toBeRemoved = null;
			for ( final SolutionMapping jp : jps ) {
				if ( restrInputSM.includedIn(jp) ) {
					if ( toBeRemoved == null )
						toBeRemoved = new HashSet<>();

					@SuppressWarnings("unchecked")
					final var _jp = (RestrictedSolMapWithInputSolMaps) jp;
					toBeRemoved.add(_jp);
				}
			}

			// For each of these restricted solution mappings ...
			if ( toBeRemoved != null ) {
				for ( final RestrictedSolMapWithInputSolMaps r : toBeRemoved ) {
					// ... move its associated input solution mappings to
					// the current restricted solution mapping, ...
					final SolutionMappingsIndex idx = r.getIndexOfInputSolMaps();
					restrInputSM.addInputSolMaps( idx.getAllSolutionMappings() );
					idx.clear();

					// ... and remove it from the solution mappings to be used
					// for creating the batches for the bind-join requests.
					solMapsForBatches.remove(r);
				}
			}
		}
	}

	/**
	 * Creates and issues the bind-join request for the given batch. The
	 * resulting {@ CompletableFuture} that will process the response to
	 * the request is added to {@link #futures}.
	 */
	protected void initiateProcessingOfBatch( final SolutionMappingsIndex batch,
	                                          final IntermediateResultElementSink sink,
	                                          final QueryProcContextExt ctx )
			throws ExecOpExecutionException
	{
		// Create the bind-join request for the current batch.
		final ReqType req = createRequest( batch.getAllSolutionMappings() );

		// Issue the request via the federation access manager.
		final CompletableFuture<RespType> f;
		try {
			f = ctx.getFederationAccessMgr().issueRequest( req, fm, ctx.ignoreRetrievalCache() );
		}
		catch ( final Exception e ) {
			// Not strictly necessary, but doesn't hurt either.
			final String msg = "Issuing a request during the execution of " +
					"a bind join at the federation member with the service" +
					"URI " + fm.getServiceURI() + " caused an exception " +
					"(type: " + e.getClass().getName() + ") with the " +
					"following message: " + e.getMessage();
			throw new ExecOpExecutionException(msg, e, this);
		}

		numberOfRequestsIssued++;

		// Create a response processor that shall handle the response
		// obtained via the bind-join request (namely, joining it with
		// the solution mappings covered by the current batch).
		final MyResponseProcessor respProc = new MyResponseProcessor( batch,
		                                                              sink );

		// Attach the response processor to the future for the request and
		// remember the future so that we can wait for its completion later.
		futures.add( f.thenAccept(respProc) );
	}

	@Override
	protected void _concludeExecution( final List<SolutionMapping> inputSolMaps,
	                                   final IntermediateResultElementSink sink,
	                                   final QueryProcContextExt ctx )
			throws ExecOpExecutionException
	{
		// Before concluding, we process the given input solution mappings
		// as usual, if there are any.
		if ( ! inputSolMaps.isEmpty() ) {
			_processCollectedInput(inputSolMaps, sink, ctx);
		}

		// If we did not have to switch into full-retrieval mode (i.e., we
		// are still in the normal bind-join mode), we need to check whether
		// the last batch of input solution mappings is still incomplete. If
		// it is, it needs to be processed now, even if incomplete.
		if ( fullResult == null && ! solMapsForBatches.isEmpty() ) {
			initiateProcessingOfBatch(solMapsForBatches, sink, ctx);
		}

		// Now we wait for all the futures to be completed. Note that this
		// needs to be done outside of the previous if-block because, even
		// if we had to switch into full-retrieval mode, we may have futures
		// from before we made that switch.
		final CompletableFuture<?>[] arr = futures.toArray( new CompletableFuture<?>[0] );
		try {
			CompletableFuture.allOf(arr).get();
		}
		catch ( final InterruptedException e ) {
			final String msg = "Waiting for the requests of this bind " +
					"join at the federation member with service URI " +
					fm.getServiceURI() + " was interrupted with the " +
					"following message: " + e.getMessage();
			throw new ExecOpExecutionException(msg, e, this);
		}
		catch ( final ExecutionException e ) {
			final String msg = "Processing the requests of this bind " +
					"join at the federation member with service URI " +
					fm.getServiceURI() + " caused an exception with " +
					"the following message: " + e.getMessage();
			throw new ExecOpExecutionException(msg, e, this);
		}
	}

	/**
	 * Such a response processor will obtain the result from a bind-join
	 * request and join that result with the solution mappings that have
	 * been covered by the batch used for creating the request.
	 */
	protected class MyResponseProcessor implements Consumer<RespType> {
		protected final SolutionMappingsIndex batch;
		protected final IntermediateResultElementSink sink;

		public MyResponseProcessor( final SolutionMappingsIndex batch,
		                            final IntermediateResultElementSink sink ) {
			this.batch = batch;
			this.sink = sink;
		}

		@Override
		public void accept( final RespType response ) {
			// check the response
			if ( response.isDefective() ) {
				recordException( response.getException().getMessage(),
				                 response.getException() );

				numberOfRequestsCompletedWithException.getAndIncrement();
				requestDurationsInMS.add( response.getRequestDuration().toMillis() );

				return;
			}

			if ( response.isError() ) {
				final String msg = "Requesting the execution of a bin join " +
						"request at the server with the service URI " +
						fm.getServiceURI() + " resulted in an error with error " +
						"code " + response.getErrorStatusCode() + " and the " +
						"following message: " + response.getErrorDescription();
				recordException(msg, null);

				numberOfRequestsCompletedWithError.getAndIncrement();
				requestDurationsInMS.add( response.getRequestDuration().toMillis() );

				return;
			}

			final Iterable<SolutionMapping> solmaps;
			try {
				solmaps = extractSolMaps(response);
			}
			catch( final UnsupportedOperationDueToRetrievalError e ) {
				// We should never end up here because we have explicitly
				// checked for a potential error or defective response before.
				throw new IllegalStateException("We should not end up here.", e);
			}

			log.info("Received response from endpoint {}, processing {} join results", fm, solmaps);

			final long outputCount;
			if ( useOuterJoinSemantics )
				outputCount = leftOuterJoin(batch, solmaps, sink);
			else
				outputCount = innerJoin(batch, solmaps, sink);

			// Update statistics.
			numberOfOutputMappingsProduced.addAndGet(outputCount);
			numberOfRequestsCompletedSuccessfully.getAndIncrement();
			requestDurationsInMS.add( response.getRequestDuration().toMillis() );
			if ( solmaps instanceof Collection c ) {
				numOfSolMapsRetrievedPerReq.add( c.size() );
			}

			// We are done here and can forget the batch, including the input
			// solution mappings from which the processed batch was created.
			batch.clear();
		}
	}

	protected void recordException( final String msg,
	                                final Exception cause ) {
		final ExecOpExecutionException e = new ExecOpExecutionException(msg, cause, this);
		recordExceptionCaughtDuringExecution(e);
	}

	protected long innerJoin( final SolutionMappingsIndex batch,
	                          final Iterable<SolutionMapping> response,
	                          final IntermediateResultElementSink sink ) {
		long outputCount = 0L;
		for ( final SolutionMapping retrievedSM : response ) {
			for ( final SolutionMapping jpFromBatch : batch.getJoinPartners(retrievedSM) ) {
				@SuppressWarnings("unchecked")
				final var r = (RestrictedSolMapWithInputSolMaps) jpFromBatch;
				final SolutionMappingsIndex idx = r.getIndexOfInputSolMaps();

				for ( final SolutionMapping jp : idx.getJoinPartners(retrievedSM) ) {
					sink.send( SolutionMappingUtils.merge(retrievedSM,jp) );
					outputCount++;
				}
			}
		}

		return outputCount;
	}

	protected long leftOuterJoin( final SolutionMappingsIndex batch,
	                              final Iterable<SolutionMapping> response,
	                              final IntermediateResultElementSink sink ) {
		long outputCount = 0L;

		// Data structure to record, per solution mapping from the batch,
		// the input solution mappings that have at least one join partner
		// among the retrieved solution mappings. This will be needed later
		// to identify the input solution mappings that did not have any
		// join partner and, thus, need to be sent to the output as is.
		// Separating the recorded input solution mappings with join partners
		// per solution mapping from the batch is an optimization that will
		// make the search for input solution mappings without join partners
		// more efficient because it reduces the search space. Another side
		// effect is that, for solution mappings from the batch for which
		// none of the input solution mappings has a join partner, we will
		// be able to send their corresponding input solution mappings to
		// the output immediately, without any further checks.
		final Map<RestrictedSolMapWithInputSolMaps, Set<SolutionMapping>>
				solMapsWithJoinPartners = new HashMap<>();

		for ( final SolutionMapping retrievedSM : response ) {
			for ( final SolutionMapping jpFromBatch : batch.getJoinPartners(retrievedSM) ) {
				@SuppressWarnings("unchecked")
				final var r = (RestrictedSolMapWithInputSolMaps) jpFromBatch;
				final SolutionMappingsIndex idx = r.getIndexOfInputSolMaps();

				for ( final SolutionMapping jp : idx.getJoinPartners(retrievedSM) ) {
					sink.send( SolutionMappingUtils.merge(retrievedSM,jp) );
					outputCount++;

					// Record the current input solution mapping in the
					// extra data structure. To do so, we may have to ...
					Set<SolutionMapping> jps = solMapsWithJoinPartners.get(r);
					if ( jps == null ) {
						// ... extend the data structure for the current
						// solution mapping from the batch.
						jps = new HashSet<>();
						solMapsWithJoinPartners.put(r, jps);
					}

					jps.add(jp);
				}
			}
		}

		// Find the input solution mappings that did not have a join
		// partner. We search for them per the solution mappings in
		// the batch.
		for ( final SolutionMapping smFromBatch : batch.getAllSolutionMappings() ) {
			@SuppressWarnings("unchecked")
			final var r = (RestrictedSolMapWithInputSolMaps) smFromBatch;

			final Set<SolutionMapping> jps = solMapsWithJoinPartners.get(r);
			for ( final SolutionMapping inputSM : r.getIndexOfInputSolMaps() ) {
				if ( jps == null || ! jps.contains(inputSM) ) {
					sink.send(inputSM);
					outputCount++;
				}
			}
		}

		return outputCount;
	}

	/**
	 * Implementations of this function should create a bind-join request
	 * for the given batch of solution mappings.
	 *
	 * Implementations can assume that the given solution mappings are already
	 * restricted to contain bindings only for the join variables, that none
	 * of the given solution mappings contains blank nodes, that none of the
	 * given solution mappings is the empty solution mapping, and that the
	 * given set of solution mappings is duplicate free and nonempty.
	 */
	protected abstract ReqType createRequest( Iterable<SolutionMapping> batch );

	/**
	 * Implementations of this function should extract solution mappings
	 * from the given response (obtained via a bind-join request).
	 *
	 * @throws UnsupportedOperationDueToRetrievalError if the given response
	 *                      does not contain retrieved data but an indication
	 *                      of a data retrieval error
	 */
	protected abstract Iterable<SolutionMapping> extractSolMaps( RespType response ) throws UnsupportedOperationDueToRetrievalError;


	// ------- functionality for full-retrieval mode ------

	/**
	 * Performs a request to retrieve all solution mappings for the query
	 * of this operator (see {@link #createExecutableReqOpForAll}), puts
	 * the retrieved solution mappings into {@link #fullResult}, and joins
	 * these retrieved solution mappings with all the input solution mappings
	 * collected so far; resulting solution mappings are send to the given sink.
	 */
	protected void switchToFullRetrievalMode( final IntermediateResultElementSink sink,
	                                          final QueryProcContextExt ctx )
			throws ExecOpExecutionException
	{
		obtainFullResult(ctx);

		// Now let's make sure that all the input solution mappings
		// collected while preparing the current set of batches are
		// joined with the retrieved solution mappings in 'fullResult'.
		for ( final SolutionMapping smForBatches : solMapsForBatches.getAllSolutionMappings() ) {
			@SuppressWarnings("unchecked")
			final var r = (RestrictedSolMapWithInputSolMaps) smForBatches;
			final SolutionMappingsIndex idx = r.getIndexOfInputSolMaps();

			for ( final SolutionMapping inputSolMap : idx.getAllSolutionMappings() ) {
				joinInFullRetrievalMode(inputSolMap, sink);
			}
		}
	}

	/**
	 * Performs a request to retrieve all solution mappings for the query
	 * of this operator (see {@link #createExecutableReqOpForAll}) and puts
	 * the retrieved solution mappings into {@link #fullResult}.
	 */
	protected void obtainFullResult( final QueryProcContextExt ctx )
			throws ExecOpExecutionException
	{
		final NullaryExecutableOp reqOp = createExecutableReqOpForAll();

		final CollectingIntermediateResultElementSink mySink = new CollectingIntermediateResultElementSink();
		try {
			reqOp.execute(mySink, ctx);
		}
		catch ( final ExecOpExecutionException e ) {
			final String msg = "Executing a request operator used by " +
					"this bind join caused an exception with the " +
					"following message: " + e.getMessage();
			throw new ExecOpExecutionException(msg, e, this);
		}

		statsOfFullRetrievalReqOp = reqOp.getStats();

		fullResult = SolutionMappingsIndexFactory.create( certainJoinVars,
		                                                  allJoinVarsAreCertain,
		                                                  mayReduce );

		for ( final SolutionMapping sm : mySink.getCollectedSolutionMappings() )
			fullResult.add(sm);
	}

	protected void joinInFullRetrievalMode( final SolutionMapping inputSolMap,
	                                        final IntermediateResultElementSink sink )
	{
		long cnt = 0L;
		boolean hasJoinPartners = false;
		for ( final SolutionMapping retrievedSM : fullResult.getJoinPartners(inputSolMap) ) {
			if ( allJoinVarsAreCertain || SolutionMappingUtils.compatible(retrievedSM, inputSolMap) ) {
				hasJoinPartners = true;
				cnt++;
				sink.send( SolutionMappingUtils.merge(retrievedSM, inputSolMap) );
			}
		}

		if ( useOuterJoinSemantics && ! hasJoinPartners ) {
			cnt++;
			sink.send(inputSolMap);
		}

		numberOfOutputMappingsProduced.addAndGet(cnt);
	}

	/**
	 * Implementations of this function should create an executable operator
	 * that can perform a request to retrieve all solution mappings for the
	 * query of this operator (i.e., not a bind-join request).
	 *
	 * The operator created by this function should throws exceptions instead
	 * of collecting them.
	 */
	protected abstract NullaryExecutableOp createExecutableReqOpForAll();


	// ------- functionality for Stats ------

	@Override
	public void resetStats() {
		super.resetStats();
		numberOfOutputMappingsProduced.set(0L);
		numberOfRequestsIssued = 0;
		numberOfRequestsCompletedSuccessfully.set(0L);
		numberOfRequestsCompletedWithException.set(0L);
		numberOfRequestsCompletedWithError.set(0L);
		requestDurationsInMS.clear();
		numOfSolMapsRetrievedPerReq.clear();
		statsOfFullRetrievalReqOp = null;
	}

	@Override
	protected ExecutableOperatorStatsImpl createStats() {
		final ExecutableOperatorStatsImpl s = super.createStats();
		s.put( "queryAsString",      query.toString() );
		s.put( "fedMemberAsString",  fm.toString() );
		s.put( "numberOfOutputMappingsProduced",   Long.valueOf(numberOfOutputMappingsProduced.get()) );
		s.put( "hadToSwitchToFullRetrievalMode",   Boolean.valueOf(fullResult != null) );
		s.put( "numberOfRequestsIssued",           Integer.valueOf(numberOfRequestsIssued) );
		s.put( "numberOfRequestsCompletedSuccessfully",   numberOfRequestsCompletedSuccessfully );
		s.put( "numberOfRequestsCompletedWithException",  numberOfRequestsCompletedWithException );
		s.put( "numberOfRequestsCompletedWithError",      numberOfRequestsCompletedWithError );
		s.put( "requestDurationsInMS",             requestDurationsInMS.toString() );
		s.put( "numberOfSolMapsRetrievedPerReqOp", numOfSolMapsRetrievedPerReq.toString() );

		if ( statsOfFullRetrievalReqOp != null) {
			s.put( "statsOfFullRetrievalReqOp",  statsOfFullRetrievalReqOp );
		}

		return s;
	}

	/**
	 * This class represents the restricted solution mappings that the
	 * bind-join algorithm collects for creating the batches of the bind-join
	 * requests, each of them together with a collection of input solution
	 * mappings that are covered by the restricted solution mapping ("covered"
	 * in the sense that the restricted solution mapping is a version of each
	 * of these input solution mappings that is restricted to the join
	 * variables and, thus, the request that contains the restricted solution
	 * mapping will retrieve join partners for these input solution mappings
	 * (if there are any).
	 */
	protected class RestrictedSolMapWithInputSolMaps extends SolutionMappingImpl
	{
		protected SolutionMappingsIndex inputSolMaps = null;

		public RestrictedSolMapWithInputSolMaps( final SolutionMapping inputSolMap,
		                                         final Set<Var> allJoinVars ) {
			super( restrict(inputSolMap, allJoinVars) );
		}

		protected static Binding restrict( final SolutionMapping inputSolMap,
		                                   final Set<Var> allJoinVars ) {
			return SolutionMappingUtils.restrict( inputSolMap.asJenaBinding(),
			                                      allJoinVars );
		}

		/**
		 * Add another input solution mapping to the collection of input
		 * solution mappings that this restricted solution mappings covers.
		 * Hence, it is assumed that the given solution mapping is compatible
		 * with this restricted solution mapping; i.e., restricting the given
		 * solution mapping to the join variables must result in this
		 * restricted solution mapping. 
		 *
		 * @param inputSolMap - the input solution mapping to be added
		 */
		public void addInputSolMap( final SolutionMapping inputSolMap ) {
			ensureIndexIsSetUp();
			inputSolMaps.add(inputSolMap);
		}

		/**
		 * Add further input solution mappings to the collection of input
		 * solution mappings that this restricted solution mappings covers.
		 * Hence, it is assumed that each of the given solution mappings is
		 * compatible with this restricted solution mapping; i.e., restricting
		 * each of the given solution mappings to the join variables must
		 * result in this restricted solution mapping. 
		 *
		 * @param it - an iterable over the input solution mappings to be added
		 */
		public void addInputSolMaps( final Iterable<SolutionMapping> it ) {
			ensureIndexIsSetUp();
			it.forEach( sm -> inputSolMaps.add(sm) );
		}

		public SolutionMappingsIndex getIndexOfInputSolMaps() {
			if ( inputSolMaps == null )
				throw new IllegalStateException();

			return inputSolMaps;
		}

		public boolean sameSolMap( final SolutionMapping other ) {
			return other.asJenaBinding().equals(jenaObj);
		}

		/**
		 * Returns <code>true</code> if the variables in this solution
		 * mapping are a proper subset of the variables in the given
		 * solution mapping and the two solution mappings are compatible.
		 * In other words, both solution mappings are the same for the
		 * subset of variables for which they both have bindings and,
		 * additionally, the given solution mapping has bindings for
		 * additional variables.
		 */
		public boolean includedIn( final SolutionMapping other ) {
			return SolutionMappingUtils.includedIn(this, other);
		}

		protected void ensureIndexIsSetUp() {
			if ( inputSolMaps != null ) return;

			inputSolMaps = SolutionMappingsIndexFactory.create( certainJoinVars,
			                                                    allJoinVarsAreCertain,
			                                                    mayReduce );
		}

	} // end of RestrictedSolMapWithInputSolMaps

}
