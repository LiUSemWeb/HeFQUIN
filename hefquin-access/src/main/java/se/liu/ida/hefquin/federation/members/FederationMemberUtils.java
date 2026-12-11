package se.liu.ida.hefquin.federation.members;

import org.apache.jena.graph.NodeFactory;
import org.apache.jena.query.Query;
import org.apache.jena.query.QueryFactory;

import se.liu.ida.hefquin.base.query.impl.SPARQLQueryImpl;
import se.liu.ida.hefquin.base.utils.URIUtils;
import se.liu.ida.hefquin.federation.FederationMember;
import se.liu.ida.hefquin.federation.access.SPARQLRequest;
import se.liu.ida.hefquin.federation.access.SolMapsResponse;
import se.liu.ida.hefquin.federation.access.UnsupportedOperationDueToRetrievalError;
import se.liu.ida.hefquin.federation.access.impl.req.SPARQLRequestImpl;
import se.liu.ida.hefquin.federation.access.impl.reqproc.SPARQLRequestProcessor;
import se.liu.ida.hefquin.federation.access.impl.reqproc.SPARQLRequestProcessorImpl;
import se.liu.ida.hefquin.federation.catalog.FederationCatalog;
import se.liu.ida.hefquin.federation.members.impl.SPARQLEndpointImpl;

public class FederationMemberUtils
{
	/**
	 * Returns the federation member registered under the given service URI.
	 * If no such member exists, attempts to discover whether the URI identifies
	 * a SPARQL endpoint. If it does, a new federation member is created, added
	 * to the federation catalog, and returned.
	 *
	 * @param serviceURI the URI identifying the service
	 * @param fedCatalog the federation catalog to look up and potentially update
	 * @return the existing or newly created federation member, or null if the
	 *         URI is invalid or does not identify a reachable SPARQL endpoint
	 */
	public static FederationMember getFederationMember( final String serviceURI,
	                                                    final FederationCatalog fedCatalog ) {
		FederationMember fm = fedCatalog.getFederationMemberByURI( serviceURI );

		if ( fm != null )
			return fm;

		if ( URIUtils.tryParseExpectedURI(serviceURI) == null )
			return null;

		if ( ! FederationMemberUtils.isSPARQLEndpoint(serviceURI) )
			return null;

		fm = new SPARQLEndpointImpl( NodeFactory.createURI(serviceURI), serviceURI, null, null );
		try {
			fedCatalog.addFederationMember(serviceURI, fm);
		}
		catch ( final IllegalArgumentException e ) {
			// Another thread may have added the member in the meantime.
			return fedCatalog.getFederationMemberByURI(serviceURI);
		}

		return fm;
	}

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
