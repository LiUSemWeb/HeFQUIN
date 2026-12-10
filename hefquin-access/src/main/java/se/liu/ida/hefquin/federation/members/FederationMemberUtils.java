package se.liu.ida.hefquin.federation.members;

import org.apache.jena.graph.NodeFactory;
import org.apache.jena.query.Query;
import org.apache.jena.query.QueryFactory;

import se.liu.ida.hefquin.base.query.impl.SPARQLQueryImpl;
import se.liu.ida.hefquin.federation.access.SPARQLRequest;
import se.liu.ida.hefquin.federation.access.SolMapsResponse;
import se.liu.ida.hefquin.federation.access.UnsupportedOperationDueToRetrievalError;
import se.liu.ida.hefquin.federation.access.impl.req.SPARQLRequestImpl;
import se.liu.ida.hefquin.federation.access.impl.reqproc.SPARQLRequestProcessor;
import se.liu.ida.hefquin.federation.access.impl.reqproc.SPARQLRequestProcessorImpl;
import se.liu.ida.hefquin.federation.members.impl.SPARQLEndpointImpl;

public class FederationMemberUtils
{
	/**
	 * Attempts to determine whether the given service URI identifies a SPARQL
	 * endpoint by executing an ASK query against it.
	 *
	 * @param serviceURI the URI of the service to check
	 * @return true if the ASK query is executed successfully and the response
	 *         contains one solution mapping; false if the request fails, the
	 *         response is defective, or the ASK query returns an empty result.
	 */
	public static boolean isSPARQLEndpoint( final String serviceURI ) {
		final SPARQLEndpoint fm = new SPARQLEndpointImpl(NodeFactory.createURI(serviceURI), serviceURI, null, null);

		final Query query = QueryFactory.create("ASK {}");
		final SPARQLRequest req = new SPARQLRequestImpl(new SPARQLQueryImpl(query));

		final SPARQLRequestProcessor processor = new SPARQLRequestProcessorImpl();
		final SolMapsResponse response = processor.performAskRequest(req, fm);

		try {
			return ! response.isError()
				&& ! response.isDefective()
				&&   response.getSize() > 0;
		}
		catch ( final UnsupportedOperationDueToRetrievalError e ) {
			return false;
		}
	}
}
