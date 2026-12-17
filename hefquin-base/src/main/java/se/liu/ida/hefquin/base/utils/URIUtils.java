package se.liu.ida.hefquin.base.utils;

import java.net.URI;
import java.net.URISyntaxException;

public class URIUtils
{
	/**
	 * Parses the given URI and verifies that it is an absolute HTTP or HTTPS URI.
	 *
	 * @param uriString the URI string to verify
	 * @return the parsed URI
	 * @throws IllegalArgumentException if the string cannot be parsed as a URI, the URI is not
	 *                                  absolute, or it does not use the HTTP or HTTPS scheme
	 */
	public static URI verifyExpectedURI( final String uriString ) {
		final URI uri = tryParseExpectedURI(uriString);

		if ( uri == null )
			throw new IllegalArgumentException( "The following URI is unexpected; it should be an HTTP URI or an HTTPS URI: " + uriString );

		return uri;
	}

	/**
	 * Attempts to parse the given URI string as an absolute HTTP or HTTPS URI.
	 *
	 * @param uriString the URI string to parse
	 * @return the parsed URI if it is valid, absolute, and uses the HTTP or HTTPS scheme;
	 *         null otherwise
	 */
	public static URI tryParseExpectedURI( final String uriString ) {
		final URI uri;
		try {
			uri = new URI(uriString);
			if (    ! uri.isAbsolute()
			     || ! (uri.getScheme().equals("http") || uri.getScheme().equals("https")) )
				return null;
			}
		catch ( final URISyntaxException ex ) {
			return null;
		}

		return uri;
	}
}
