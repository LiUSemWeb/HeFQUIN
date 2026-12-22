package se.liu.ida.hefquin.cli;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.file.Files;

import org.junit.Test;

public class MaterializeRDFViewFromRMLTest
{
	private static final String mappingFile = "src/test/resources/ExampleMappingTest.ttl";
	private static final String mappingWithJoinFile = "src/test/resources/ExampleRMLMapping.ttl";

	@Test
	public void runWithValidArgs() {
		final ByteArrayOutputStream baos = new ByteArrayOutputStream();
		System.setOut( new PrintStream(baos) );

		// Run CLI
		final String[] args = new String[] { "--mapping=" + mappingFile };
		final int exitCode = new MaterializeRDFViewFromRML(args).mainRun(false, false);
		assertEquals( 0, exitCode );

		// Check result
		final String result = baos.toString().replaceAll("\r", "");
		assertTrue( result.contains("http://example.org/totalCases") );
	}

	@Test
	public void runWithMissingMapping() {
		final MaterializeRDFViewFromRML cmd = new MaterializeRDFViewFromRML( new String[]{} );

		assertThrows( IllegalArgumentException.class, cmd::validateMappingArg );
	}

	@Test
	public void outputToFile_createsExpectedResult() throws Exception {
		final File out = File.createTempFile( "hefquin", ".nt" );
		out.deleteOnExit();

		final String[] args = {
			"--mapping=" + mappingFile,
			"--outputToFile=" + out.getAbsolutePath()
		};

		final int exitCode = new MaterializeRDFViewFromRML(args).mainRun(false, false);
		assertEquals( 0, exitCode );

		final String result = Files.readString( out.toPath() );
		assertTrue( result.contains("http://example.org/totalCases") );
	}

	@Test
	public void outputToFile_withJoin_createsExpectedResult() throws Exception {
		final File out = File.createTempFile("hefquin", ".nt");
		out.deleteOnExit();

		final String[] args = {
			"--mapping=" + mappingWithJoinFile,
			"--outputToFile=" + out.getAbsolutePath()
		};

		final int exitCode = new MaterializeRDFViewFromRML(args).mainRun(false, false);
		assertEquals(0, exitCode);

		final String result = Files.readString(out.toPath());

		assertTrue( result.contains("<http://example.org/person/1> <http://example.org/follows> <http://example.org/person/2>") );

		assertTrue( result.contains("<http://example.org/person/1> <http://example.org/follows> <http://example.org/person/3>") );

		assertTrue( result.contains("<http://example.org/person/2> <http://example.org/follows> <http://example.org/person/3>") );
	}

	@Test
	public void invalidArg() {
		final ByteArrayOutputStream baos = new ByteArrayOutputStream();
		System.setErr( new PrintStream(baos) );

		// Run CLI
		final String[] args = new String[] { "--invalid" };
		final int exitCode = new MaterializeRDFViewFromRML(args).mainRun(false, false);
		assertEquals(1, exitCode);

		// Check result
		final String result = baos.toString();
		assertTrue( result.startsWith("Unknown argument: invalid") );
	}
}
