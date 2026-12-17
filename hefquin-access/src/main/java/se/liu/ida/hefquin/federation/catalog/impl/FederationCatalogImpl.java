package se.liu.ida.hefquin.federation.catalog.impl;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import se.liu.ida.hefquin.federation.FederationMember;
import se.liu.ida.hefquin.federation.catalog.FederationCatalog;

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
	public FederationMember getFederationMemberByURI( final String uri ) {
		return membersByURI.get(uri);
	}

	@Override
	public void addFederationMember( final FederationMember fm ) {
		final String uri = fm.getServiceURI();
		if ( membersByURI.containsKey(uri) )
			throw new IllegalArgumentException( "The federation catalog already contains a member with service URI: " + uri );

		membersByURI.put(uri, fm);

		if ( members != null )
			members.add(fm);
	}
}
