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
	 * Returns the federation member with the given service URI, or null if no
	 * such federation member exists in this catalog.
	 */
	FederationMember getFederationMemberByURI( String serviceURI );

	/**
	 * Adds the given federation member to this catalog, identified by the URI stored in the federation member itself.
	 * The member is also added to the set of all federation members maintained by this catalog.
	 * @throws IllegalArgumentException if a federation member with the given URI already exists in this catalog.
	 */
	void addFederationMember( FederationMember fm ) throws IllegalArgumentException;
}
