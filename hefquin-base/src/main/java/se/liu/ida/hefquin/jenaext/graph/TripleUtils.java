package se.liu.ida.hefquin.jenaext.graph;

import java.util.Set;

import org.apache.jena.graph.Node;
import org.apache.jena.graph.Triple;
import org.apache.jena.sparql.core.Var;
import org.apache.jena.sparql.util.VarUtils;

/**
 * This class provides useful functionality
 * related to Jena's {@link Triple} class.
 */
public class TripleUtils
{
	/**
	 * Assuming the given {@link Triple} is a triple pattern, this function
	 * returns the number of times any variable is mentioned in this triple
	 * pattern. If the same variable is mentioned multiple times, then each
	 * of these mentions is counted.
	 */
	public static int getNumberOfVarMentions( final Triple tp ) {
		int n = 0;
		if ( tp.getSubject().isVariable() )   { n += 1; }
		if ( tp.getPredicate().isVariable() ) { n += 1; }
		if ( tp.getObject().isVariable() )    { n += 1; }
		return n;
	}

	/**
	 * Assuming the given {@link Triple} is a triple pattern, this function
	 * returns the number of times any RDF term is mentioned in this triple
	 * pattern. If the same term is mentioned multiple times, then each of
	 * these mentions is counted.
	 */
	public static int getNumberOfTermMentions( final Triple tp ) {
		int n = 0;
		if ( ! tp.getSubject().isVariable() )   { n += 1; }
		if ( ! tp.getPredicate().isVariable() ) { n += 1; }
		if ( ! tp.getObject().isVariable() )    { n += 1; }
		return n;
	}

	/**
	 * Assuming the given {@link Triple} is a triple pattern, this function
	 * returns the set of variables contained in this triple pattern.
	 */
	public static Set<Var> getVariablesInPattern( final Triple tp ) {
		return VarUtils.getVars(tp);
	}


	/**
	 * Checks whether the given node is a blank node or a triple term
	 * that recursively contains a blank node.
	 */
	public static boolean containsBlankNodes( final Node node ) {
		if ( node.isBlank() )
			return true;

		return node.isTripleTerm() && containsBlankNodes(node.getTriple());
	}

	/**
	 * Checks whether the given triple contains a blank node in its subject,
	 * predicate, or object, including within nested triple terms.
	 */
	public static boolean containsBlankNodes( final Triple triple ) {
		final Node s = triple.getSubject();
		final Node p = triple.getPredicate();
		final Node o = triple.getObject();

		if ( s.isBlank() || p.isBlank() || o.isBlank() )
			return true;

		if ( s.isTripleTerm() && containsBlankNodes(s.getTriple()) )
			return true;

		if ( o.isTripleTerm() && containsBlankNodes(o.getTriple()) )
			return true;

		return false;
	}

}
