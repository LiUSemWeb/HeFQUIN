package se.liu.ida.hefquin.federation.members.impl;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import se.liu.ida.hefquin.federation.FederationTestBase;
import se.liu.ida.hefquin.federation.members.FederationMemberUtils;

public class FederationMemberUtilsTest extends FederationTestBase
{
	@Test
	public void federationMemberIsSPARQLEndpoint() {
		if ( ! skipLiveWebTests ) {
			assertTrue( FederationMemberUtils.isSPARQLEndpoint("https://dbpedia.org/sparql") );
		}
	}

	@Test
	public void federationMemberIsNotSPARQLEndpoint() {
		if ( ! skipLiveWebTests ) {
			assertFalse( FederationMemberUtils.isSPARQLEndpoint("<http://example.com>") );
		}
	}
}
