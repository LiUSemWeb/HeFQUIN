package se.liu.ida.hefquin.federation.members.impl;

import static org.junit.Assert.assertTrue;

import java.util.concurrent.CompletableFuture;

import org.junit.Test;

import se.liu.ida.hefquin.federation.FederationMember;
import se.liu.ida.hefquin.federation.FederationTestBase;
import se.liu.ida.hefquin.federation.access.CardinalityResponse;
import se.liu.ida.hefquin.federation.access.DataRetrievalRequest;
import se.liu.ida.hefquin.federation.access.DataRetrievalResponse;
import se.liu.ida.hefquin.federation.access.FederationAccessManager;
import se.liu.ida.hefquin.federation.access.FederationAccessStats;
import se.liu.ida.hefquin.federation.access.SPARQLRequest;
import se.liu.ida.hefquin.federation.access.SolMapsResponse;
import se.liu.ida.hefquin.federation.access.impl.reqproc.SPARQLRequestProcessorImpl;
import se.liu.ida.hefquin.federation.members.FederationMemberUtils;
import se.liu.ida.hefquin.federation.members.SPARQLEndpoint;

public class FederationMemberUtilsTest extends FederationTestBase
{
	@Test
	public void federationMemberIsSPARQLEndpoint() {
		if ( ! skipLiveWebTests ) {
			assertTrue( FederationMemberUtils.tryGetSPARQLEndpoint("https://dbpedia.org/sparql", new FederationAccessManagerForTest(), false) != null );
		}
	}

	@Test
	public void federationMemberIsNotSPARQLEndpoint() {
		if ( ! skipLiveWebTests ) {
			assertTrue( FederationMemberUtils.tryGetSPARQLEndpoint("http://example.com", new FederationAccessManagerForTest(), false) == null );
		}
	}


	protected static class FederationAccessManagerForTest implements FederationAccessManager
	{
		@Override
		public < ReqType extends DataRetrievalRequest,
		         RespType extends DataRetrievalResponse<?>,
		         MemberType extends FederationMember >
		CompletableFuture<RespType> issueRequest( final ReqType req,
		                                          final MemberType fm,
		                                          final boolean ignoreRetrievalCache ) {
			if ( req instanceof SPARQLRequest reqSPARQL && fm instanceof SPARQLEndpoint fmSPARQL ) {
				@SuppressWarnings("unchecked")
				final CompletableFuture<RespType> resp = (CompletableFuture<RespType>) _issueRequest(reqSPARQL, fmSPARQL);
				return resp;
			}

			throw new UnsupportedOperationException();
		}

		protected CompletableFuture<SolMapsResponse> _issueRequest( final SPARQLRequest req,
		                                                            final SPARQLEndpoint fm ) {
			final SolMapsResponse response = new SPARQLRequestProcessorImpl().performRequest(req, fm);

			return CompletableFuture.completedFuture(response);
		}

		@Override
		public < ReqType extends DataRetrievalRequest,
				RespType extends DataRetrievalResponse<?>,
				MemberType extends FederationMember >
		CompletableFuture<CardinalityResponse> issueCardinalityRequest(
				final ReqType req,
				final MemberType fm,
				final boolean ignoreCardinalityCache ) {
			throw new UnsupportedOperationException();
		}

		@Override
		public void resetStats() { throw new UnsupportedOperationException(); }

		@Override
		public FederationAccessStats getStats() { throw new UnsupportedOperationException(); }

		@Override
		public void shutdown() { } // do nothing
	}

}
