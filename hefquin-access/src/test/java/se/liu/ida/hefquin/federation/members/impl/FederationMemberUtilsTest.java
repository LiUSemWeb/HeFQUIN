package se.liu.ida.hefquin.federation.members.impl;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import se.liu.ida.hefquin.federation.FederationTestBase;
import se.liu.ida.hefquin.federation.members.FederationMemberUtils;

public class FederationMemberUtilsTest extends FederationTestBase
{
	@Test
	public void federationMemberIsSPARQLEndpoint() {
		if ( ! skipLiveWebTests ) {
			assertTrue( FederationMemberUtils.tryGetSPARQLEndpoint("https://dbpedia.org/sparql") != null );
		}
	}

	@Test
	public void federationMemberIsNotSPARQLEndpoint() {
		if ( ! skipLiveWebTests ) {
			assertTrue( FederationMemberUtils.tryGetSPARQLEndpoint("http://example.com") == null );
		}
	}
}
