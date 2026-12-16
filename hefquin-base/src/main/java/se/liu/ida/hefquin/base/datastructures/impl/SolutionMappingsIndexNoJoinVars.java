package se.liu.ida.hefquin.base.datastructures.impl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;

import org.apache.jena.graph.Node;
import org.apache.jena.sparql.core.Var;

import se.liu.ida.hefquin.base.data.SolutionMapping;

/**
 * This is a special implementation of {@link SolutionMappingsIndex} that
 * can be used for cases in which ALL indexed solution mappings should be
 * returned as join partners. This is useful for joins between subpatterns
 * that do not have any variable in common (i.e., no join variables).
 *
 * When creating this index, it is possible to choose between two options
 * for handling duplicates when solution mappings are added to the index:
 * One options is to add any given solution mapping, no matter whether
 * that solution mapping is a duplicate of an earlier-added solution
 * mapping or not. The other option is to ignore duplicates; i.e., for
 * any given solution mapping, add this solution mapping to the index
 * only if it is not a duplicate of an earlier-added solution mapping.
 * Hence, by using the first option, the index can cover a multiset of
 * solution mappings, whereas the second option can be used to enforce
 * set semantics.
 */
public class SolutionMappingsIndexNoJoinVars extends SolutionMappingsIndexBase
{
	protected final Collection<SolutionMapping> indexedSolMaps;

	public SolutionMappingsIndexNoJoinVars( final boolean dropDuplicates ) {
		if ( dropDuplicates )
			indexedSolMaps = new HashSet<>();
		else
			indexedSolMaps = new ArrayList<>();
	}

	@Override
	public boolean add( final SolutionMapping sm ) {
		return indexedSolMaps.add(sm);
	}

	@Override
	public Iterable<SolutionMapping> getJoinPartners( final SolutionMapping sm ) throws UnsupportedOperationException {
		return indexedSolMaps;
	}

	@Override
	public Iterable<SolutionMapping> findSolutionMappings( final Var var, final Node value ) throws UnsupportedOperationException {
		throw new UnsupportedOperationException();
	}

	@Override
	public Iterable<SolutionMapping> findSolutionMappings( final Var var1, final Node value1,
	                                                       final Var var2, final Node value2 ) throws UnsupportedOperationException {
		throw new UnsupportedOperationException();
	}

	@Override
	public Iterable<SolutionMapping> findSolutionMappings( final Var var1, final Node value1,
	                                                       final Var var2, final Node value2,
	                                                       final Var var3, final Node value3 ) throws UnsupportedOperationException {
		throw new UnsupportedOperationException();
	}

	@Override
	public Iterable<SolutionMapping> getAllSolutionMappings() {
		return indexedSolMaps;
	}

	@Override
	public void clear() {
		indexedSolMaps.clear();
	}

	@Override
	public boolean contains( final Object obj ) {
		throw new UnsupportedOperationException();
	}

	@Override
	public boolean isEmpty() {
		return indexedSolMaps.isEmpty();
	}

	@Override
	public int size() {
		return indexedSolMaps.size();
	}

}
