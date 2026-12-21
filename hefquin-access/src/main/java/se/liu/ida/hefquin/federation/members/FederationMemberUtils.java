package se.liu.ida.hefquin.federation.members;

import org.apache.jena.graph.NodeFactory;
import org.apache.jena.query.Query;
import org.apache.jena.query.QueryFactory;

import se.liu.ida.hefquin.base.query.impl.SPARQLQueryImpl;
import se.liu.ida.hefquin.base.utils.URIUtils;
import se.liu.ida.hefquin.federation.FederationMember;
import se.liu.ida.hefquin.federation.access.FederationAccessException;
import se.liu.ida.hefquin.federation.access.FederationAccessManager;
import se.liu.ida.hefquin.federation.access.FederationAccessUtils;
import se.liu.ida.hefquin.federation.access.SPARQLRequest;
import se.liu.ida.hefquin.federation.access.SolMapsResponse;
import se.liu.ida.hefquin.federation.access.UnsupportedOperationDueToRetrievalError;
import se.liu.ida.hefquin.federation.access.impl.req.SPARQLRequestImpl;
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
	 * @param serviceURI           the URI identifying the service
	 * @param fedCatalog           the federation catalog to look up and potentially update
	 * @param fedAccessMgr         the federation access manager used to execute the discovery request
	 * @param ignoreRetrievalCache whether to bypass the retrieval cache when executing the discovery request
	 * @return the existing or newly created federation member, or null if the
	 *         URI is invalid or does not identify a reachable SPARQL endpoint
	 */
	public static FederationMember getFederationMember( final String serviceURI,
	                                                    final FederationCatalog fedCatalog,
	                                                    final FederationAccessManager fedAccessMgr,
	                                                    final boolean ignoreRetrievalCache ) {
		FederationMember fm = fedCatalog.getFederationMemberByURI( serviceURI );

		if ( fm != null )
			return fm;

		if ( URIUtils.tryParseExpectedURI(serviceURI) == null )
			return null;

		fm = tryGetSPARQLEndpoint(serviceURI, fedAccessMgr, ignoreRetrievalCache);
		if ( fm == null )
			return null;

		try {
			fedCatalog.addFederationMember(fm);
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
	 * @param serviceURI           the URI of the service to check
	 * @param fedAccessMgr         the federation access manager used to execute the ASK request
	 * @param ignoreRetrievalCache whether to bypass the retrieval cache when executing the request
	 * @return the discovered SPARQL endpoint if the request succeeds and the
	 *         response contains one solution mapping; null otherwise
	 */
	public static SPARQLEndpoint tryGetSPARQLEndpoint( final String serviceURI,
	                                                   final FederationAccessManager fedAccessMgr,
	                                                   final boolean ignoreRetrievalCache ) {
		final SPARQLEndpoint fm = new SPARQLEndpointImpl(NodeFactory.createURI(serviceURI), serviceURI, null, null);

		final Query query = QueryFactory.create("ASK {}");
		final SPARQLRequest req = new SPARQLRequestImpl(new SPARQLQueryImpl(query));

		final SolMapsResponse response;
		try {
			response = FederationAccessUtils.performRequest(fedAccessMgr, ignoreRetrievalCache, req, fm);
		} catch ( final FederationAccessException e ) {
			return null;
		}

		try {
			if (   ! response.isError()
				&& ! response.isDefective()
				&&   response.getSize() > 0 )
				return fm;
		}
		catch ( final UnsupportedOperationDueToRetrievalError e ) {
			return null;
		}

		return null;
	}
}
