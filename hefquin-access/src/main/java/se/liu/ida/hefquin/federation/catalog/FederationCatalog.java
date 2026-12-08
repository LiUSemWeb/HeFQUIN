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
	 * Returns the federation member registered under the given service URI.
	 * If no such member exists, attempts to discover whether the URI identifies
	 * a SPARQL endpoint. If it does, a new federation member is created, added
	 * to the federation catalog, and returned.
	 *
	 * @param serviceURI the URI identifying the service
	 * @return the existing or newly created federation member, or null if the
	 *         URI is invalid or does not identify a reachable SPARQL endpoint
	 */
	FederationMember getOrCreateFederationMember( String uri );

	/**
	 * Returns the federation member identified by the given URI, or null if no
	 * such federation member exists in this catalog.
	 */
	FederationMember getFederationMemberByURI( String uri );
}
