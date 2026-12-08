package se.liu.ida.hefquin.federation.catalog.impl;

import java.net.URI;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.apache.jena.graph.NodeFactory;
import org.apache.jena.query.QueryExecution;
import org.apache.jena.sparql.exec.http.QueryExecutionHTTPBuilder;

import se.liu.ida.hefquin.base.net.http.HttpClientProvider;
import se.liu.ida.hefquin.base.utils.URIUtils;
import se.liu.ida.hefquin.federation.FederationMember;
import se.liu.ida.hefquin.federation.catalog.FederationCatalog;
import se.liu.ida.hefquin.federation.members.impl.SPARQLEndpointImpl;

public class FederationCatalogImpl implements FederationCatalog
{
	protected final Map<String, FederationMember> membersByURI;
	protected Set<FederationMember> members = null;

	public FederationCatalogImpl() {
		this( new HashMap<String, FederationMember>() );
	}

	public FederationCatalogImpl( final Map<String, FederationMember> membersByURI ) {
		assert membersByURI != null;
		this.membersByURI = membersByURI;
	}

	@Override
	public Set<FederationMember> getAllFederationMembers() {
		if ( members == null ) {
			members = new HashSet<>( membersByURI.values() );
		}

		return members;
	}

	@Override
	public FederationMember getOrCreateFederationMember( final String serviceURI ) {
		FederationMember fm = getFederationMemberByURI( serviceURI );

		if ( fm != null )
			return fm;

		final URI uri = URIUtils.tryParseExpectedURI(serviceURI);

		if ( uri == null )
			return null;

		if ( ! isSPARQLEndpoint(serviceURI) )
			return null;

		fm = new SPARQLEndpointImpl( NodeFactory.createURI(serviceURI), serviceURI, null, null );
		if ( fm != null )
			addMember(serviceURI, fm);

		return fm;
	}

	@Override
	public FederationMember getFederationMemberByURI( final String uri ) {
		return membersByURI.get(uri);
	}

	public void addMember( final String uri, final FederationMember fm ) {
		membersByURI.put(uri, fm);

		if ( members != null ) {
			members.add(fm);
		}
	}

	/**
	 * Checks whether the given URI identifies a SPARQL endpoint by attempting
	 * to execute an ASK query against it.
	 *
	 * @param serviceURI the URI to check
	 * @return true if the endpoint successfully responds to the ASK query;
	 *         false otherwise
	 */
	protected boolean isSPARQLEndpoint( final String serviceURI ) {
		try ( QueryExecution qe = QueryExecutionHTTPBuilder.create()
				.endpoint(serviceURI)
				.httpClient(HttpClientProvider.client(5000L))
				.query("ASK {}")
				.timeout(10000L, TimeUnit.MILLISECONDS)
				.build() ) {

			qe.execAsk();
			return true;
		}
		catch ( final Exception e ) {
			return false;
		}
	}

}
