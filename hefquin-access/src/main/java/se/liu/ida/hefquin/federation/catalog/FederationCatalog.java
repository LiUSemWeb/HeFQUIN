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
	 * Adds the given federation member to this catalog, using the service URI of the federation member itself.
	 * @throws IllegalArgumentException if a federation member with the service URI already exists in this catalog.
	 */
	void addFederationMember( FederationMember fm ) throws IllegalArgumentException;
}
