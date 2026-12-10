package se.liu.ida.hefquin.federation.access.impl.reqproc;

import se.liu.ida.hefquin.federation.FederationMember;
import se.liu.ida.hefquin.federation.access.DataRetrievalRequest;
import se.liu.ida.hefquin.federation.access.SPARQLRequest;
import se.liu.ida.hefquin.federation.access.SolMapsResponse;
import se.liu.ida.hefquin.federation.members.SPARQLEndpoint;

public interface SPARQLRequestProcessor
	extends SolMapRetrievalProcessor<SPARQLRequest,SPARQLEndpoint>
{

	@Override
	default boolean isSupportedRequestType( final Class<? extends DataRetrievalRequest> t ) {
		return SPARQLRequest.class.isAssignableFrom(t);
	}

	@Override
	default boolean isSupportedMemberType( final Class<? extends FederationMember> t ) {
		return SPARQLEndpoint.class.isAssignableFrom(t);
	}

	/**
	 * Performs the given ASK request against the specified SPARQL endpoint.
	 *
	 * @param req the SPARQL request to execute
	 * @param fm  the SPARQL endpoint against which to execute the request
	 * @return a response containing one empty solution mapping if the ASK query
	 *         evaluates to true, or no solution mappings if it evaluates to false;
	 *         contains a federation access error if the request fails
	 */
	SolMapsResponse performAskRequest( final SPARQLRequest req, final SPARQLEndpoint fm );
}
