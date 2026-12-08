package se.liu.ida.hefquin.federation.catalog;

import java.util.Set;

import se.liu.ida.hefquin.federation.FederationMember;

public interface FederationCatalog
{
	/**
	 * Returns an {@link Iterable} over all federation members in this catalog.
	 */
	Set<FederationMember> getAllFederationMembers();

	/**
	 * Returns the federation member identified by the given URI, or null if no
	 * such federation member exists in this catalog.
	 */
	FederationMember getFederationMemberByURI( String uri );

	/**
	 * Adds the given federation member to this catalog under the given URI.
	 */
	void addMember( String uri, FederationMember fm );
}
