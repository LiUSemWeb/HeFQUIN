package se.liu.ida.hefquin.federation.access;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import se.liu.ida.hefquin.federation.FederationMember;
import se.liu.ida.hefquin.federation.access.impl.req.BRTPFRequestImpl;
import se.liu.ida.hefquin.federation.access.impl.req.TPFRequestImpl;

public class FederationAccessUtils
{
	public static < ReqType extends DataRetrievalRequest,
	                RespType extends DataRetrievalResponse<?>,
	                MemberType extends FederationMember >
	RespType performRequest( final FederationAccessManager fedAccessMgr,
	                         final boolean ignoreRetrievalCache,
	                         final ReqType req,
	                         final MemberType fm ) throws FederationAccessException
	{
		final CompletableFuture<RespType> f = fedAccessMgr.issueRequest( req, fm, ignoreRetrievalCache );

		try {
			return f.get();
		}
		catch ( final InterruptedException e ) {
			final String msg = "Unexpected interruption when getting the " +
					"response to a data retrieval request to the federation " +
					"member with service URI " + fm.getServiceURI() +
					"(interruption message: " + e.getMessage() + ")";
			throw new FederationAccessException(msg, e, req, fm);
		}
		catch ( final ExecutionException e ) {
			final String msg = "Getting the response to a data retrieval " +
					"request to the federation member with service URI " +
					fm.getServiceURI() + " caused an exception with the " +
					"following message: " + e.getMessage();
			throw new FederationAccessException(msg, e, req, fm);
		}
	}

	public static TPFRequest ensureTPFRequest( final TriplePatternRequest req ) {
		if ( req instanceof TPFRequest t ) return t;

		return new TPFRequestImpl( req.getQueryPattern() );
	}

	public static BRTPFRequest ensureBRTPFRequest( final BindingsRestrictedTriplePatternRequest req ) {
		if ( req instanceof BRTPFRequest b ) return b;

		return new BRTPFRequestImpl( req.getTriplePattern(),
		                             req.getSolutionMappings() );
	}
}
