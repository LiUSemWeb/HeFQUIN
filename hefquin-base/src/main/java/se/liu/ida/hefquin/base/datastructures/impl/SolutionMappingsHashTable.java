package se.liu.ida.hefquin.base.datastructures.impl;

import java.util.*;

import org.apache.jena.graph.Node;
import org.apache.jena.sparql.core.Var;

import org.apache.jena.sparql.engine.binding.Binding;

import se.liu.ida.hefquin.base.data.SolutionMapping;
import se.liu.ida.hefquin.base.data.utils.FilteringIteratorForSolMaps_OneVarBinding;
import se.liu.ida.hefquin.base.data.utils.FilteringIteratorForSolMaps_TwoVarsBindings;
import se.liu.ida.hefquin.base.data.utils.SolutionMappingUtils;
import se.liu.ida.hefquin.base.data.utils.SolutionMappingsIteratorOverCollectionOfLists;

/**
 * This is a hash table based implementation of {@link SolutionMappingsIndex}
 * that can be used for indexes that are meant to be used for cases in which
 * adding and probing into the index may not happen concurrently.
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
 *
 * As mentioned above, this implementation assumes that adding and probing
 * into the index may not happen concurrently. Based on this assumption,
 * for every method that returns an {@link Iterable} of solution mappings,
 * the {@link Iterable} that it returns is directly based on an internal
 * data structure (rather than being a new {@link Iterable} into which the  
 * solution mappings have been copied). For cases in which the assumption
 * does not hold (i.e., cases in which adding and probing into the index
 * may actually happen concurrently), an object of this class may simply
 * be wrapped in a {@link SolutionMappingsIndexForMixedUsage} which then
 * creates a new {@link Iterable} for every {@link Iterable} returned by
 * this implementation. 
 *
 * Another assumption of this implementation is that the only variables
 * relevant for index look-ups are the variables on which the index is built.
 * In other words, the assumption is that the only variables that the solution
 * mappings added to the index have in common with the solution mappings
 * given to the method {@link #getJoinPartners(SolutionMapping)} are the
 * variables on which the index is built. For cases in which this assumption
 * does not hold, a {@link SolutionMappingsIndexWithPostMatching} can be
 * used to wrap a {@link SolutionMappingsHashTable}.
 *
 * This implementation is generic in the sense that it can be used for an index
 * on an arbitrary number of variables. As a consequence, it is not the most
 * efficient implementation for cases in which the possible number of variables
 * is fix. More efficient alternatives for the cases in which the number of
 * variables is one or two are {@link SolutionMappingsHashTableBasedOnOneVar}
 * and {@link SolutionMappingsHashTableBasedOnTwoVars}, respectively. 
 */
public class SolutionMappingsHashTable extends SolutionMappingsIndexBase
{
	protected final Map<List<Node>, List<SolutionMapping>> map = new HashMap<>();
	protected final List<Var> indexVariables;
	protected final boolean dropDuplicates;

	/**
	 * @param joinVariables - the list of variables on which this index is built
     * @param dropDuplicates - if {@code true}, then {@link #add(SolutionMapping)}
     *                         does not insert the given solution mapping into the
     *                         index if the index already contains an identical
     *                         solution mapping; if {@code false}, then the given
     *                         solution mapping is inserted no matter whether it
     *                         is a duplicate of an already inserted solution
     *                         mapping or not
	 */
	public SolutionMappingsHashTable( final List<Var> joinVariables,
	                                  final boolean dropDuplicates ){
		assert ! joinVariables.isEmpty();
		this.indexVariables = joinVariables;
		this.dropDuplicates = dropDuplicates;
	}

	public SolutionMappingsHashTable( final Set<Var> joinVariables,
	                                  final boolean dropDuplicates ) {
		this( new ArrayList<>(joinVariables), dropDuplicates );
	}

	@Override
	public boolean contains( final Object o ) {
		if ( isEmpty() ) return false;

		if( o instanceof SolutionMapping sm ) {
			if ( ! hasAllIndexVariables(sm) ) return false;

			final List<Node> valKeys = getVarKeys(sm);
			assert valKeys != null;
			final List<SolutionMapping> solMapList = map.get(valKeys);

			if ( solMapList == null ) return false;

			for ( final SolutionMapping sm2 : solMapList ) {
				if ( sm == sm2 || SolutionMappingUtils.equals(sm, sm2) )
					return true;
			}
		}

		return false;
	}

	@Override
	public Iterable<SolutionMapping> getAllSolutionMappings() {
		return SolutionMappingsIteratorOverCollectionOfLists.createAsIterable( map.values() );
	}

	@Override
	protected boolean _add( final SolutionMapping sm ) {
		final List<Node> valKeys = getVarKeys(sm);

		if ( valKeys == null ) {
			throw new IllegalArgumentException("The given solution mapping (" + sm.toString() + ") does not have a value for one of the index variables (" + indexVariables.toString() + ").");
		}

		List<SolutionMapping> solMapList = map.get(valKeys);
		if ( solMapList == null) {
			solMapList = new ArrayList<>();
			map.put(valKeys, solMapList);
		}
		else if ( dropDuplicates && solMapList.contains(sm) ) {
			// Ignore the given solution mapping if it is a duplicate
			// of an earlier-added solution mapping and we are in the
			// drop-duplicates mode.
			return false;
		}

		solMapList.add(sm);
		return true;
	}

	@Override
	protected void _clear() {
		for ( final List<SolutionMapping> l : map.values() ) {
			l.clear();
		}

		map.clear();
	}

	@Override
	protected boolean _remove( final SolutionMapping sm ) {
		final List<Node> valKeys = getVarKeys(sm);
		if ( valKeys == null ) return false;

		final List<SolutionMapping> solMapList = map.get(valKeys);
		if ( solMapList == null ) return false;

		return solMapList.remove(sm);
	}

	@Override
	public Iterable<SolutionMapping> getJoinPartners( final SolutionMapping sm ) {
		if ( ! hasAllIndexVariables(sm) ) {
			return getAllSolutionMappings();
		}
		else {
			final List<Node> valKeys = getVarKeys(sm);
			assert valKeys != null;
			return returnLookupResultOrEmptyList(valKeys);
		}
	}

	@Override
	public Iterable<SolutionMapping> findSolutionMappings( final Var var,
	                                                       final Node value ) {
		if ( ! indexVariables.contains(var) ) {
			return getAllSolutionMappings();
		}
		else if ( indexVariables.size() > 1 ) {
			return findSolutionMappingsLastResort(var, value);
		}
		else {
			final List<Node> valKeyL = Arrays.asList(value);
			return returnLookupResultOrEmptyList(valKeyL);
		}
	}

	@Override
	public Iterable<SolutionMapping> findSolutionMappings(
			final Var var1, final Node value1,
			final Var var2, final Node value2 ) {
		if ( indexVariables.size() == 1 ) {
			if ( indexVariables.contains(var1) ) {
				final Iterable<SolutionMapping> it = findSolutionMappings(var1, value1);
				return FilteringIteratorForSolMaps_OneVarBinding.createAsIterable(it, var2, value2);
			}
			else if ( indexVariables.contains(var2) ) {
				final Iterable<SolutionMapping> it = findSolutionMappings(var2, value2);
				return FilteringIteratorForSolMaps_OneVarBinding.createAsIterable(it, var1, value1);
			}
			else {
				return findSolutionMappingsLastResort(var1, value1, var2, value2);
			}
		}

		if ( indexVariables.size() > 2 ) {
			return findSolutionMappingsLastResort(var1, value1, var2, value2);
		}

		// at this point we know that joinVariables.size() == 2

		if (    (indexVariables.contains(var1) && ! indexVariables.contains(var2))
		     || (indexVariables.contains(var2) && ! indexVariables.contains(var1)) )
		{
			return findSolutionMappingsLastResort(var1, value1, var2, value2);
		}

		final List<Node> valKeyL = new ArrayList<>();
		for ( final Var v : indexVariables ) {
			if( v.equals(var1) ) {
				valKeyL.add(value1);
			}
			else {
				valKeyL.add(value2);
			}
		}

		return returnLookupResultOrEmptyList(valKeyL);
	}

	@Override
	public Iterable<SolutionMapping> findSolutionMappings(
			final Var var1, final Node value1,
			final Var var2, final Node value2,
			final Var var3, final Node value3 )
	{
		final boolean c1 = indexVariables.contains(var1);
		final boolean c2 = indexVariables.contains(var2);
		final boolean c3 = indexVariables.contains(var3);

		if ( indexVariables.size() == 1 ) {
			if ( c1 ) {
				final Iterable<SolutionMapping> it = findSolutionMappings(var1, value1);
				return FilteringIteratorForSolMaps_TwoVarsBindings.createAsIterable(it, var2, value2, var3, value3);
			}
			else if ( c2 ) {
				final Iterable<SolutionMapping> it = findSolutionMappings(var2, value2);
				return FilteringIteratorForSolMaps_TwoVarsBindings.createAsIterable(it, var1, value1, var3, value3);
			}
			else if ( c3 ) {
				final Iterable<SolutionMapping> it = findSolutionMappings(var3, value3);
				return FilteringIteratorForSolMaps_TwoVarsBindings.createAsIterable(it, var1, value1, var2, value2);
			}
			else {
				return findSolutionMappingsLastResort(var1, value1, var2, value2, var3, value3);
			}
		}

		if ( indexVariables.size() == 2 ) {
			if ( c1 && c2 ) {
				final Iterable<SolutionMapping> it = findSolutionMappings(var1, value1, var2, value2);
				return FilteringIteratorForSolMaps_OneVarBinding.createAsIterable(it, var3, value3);
			}
			else if ( c1 && c3 ) {
				final Iterable<SolutionMapping> it = findSolutionMappings(var1, value1, var3, value3);
				return FilteringIteratorForSolMaps_OneVarBinding.createAsIterable(it, var2, value2);
			}
			else if ( c2 && c3 ) {
				final Iterable<SolutionMapping> it = findSolutionMappings(var2, value2, var3, value3);
				return FilteringIteratorForSolMaps_OneVarBinding.createAsIterable(it, var1, value1);
			}
			else {
				return findSolutionMappingsLastResort(var1, value1, var2, value2, var3, value3);
			}
		}

		if ( indexVariables.size() > 3 ) {
			return findSolutionMappingsLastResort(var1, value1, var2, value2, var3, value3);
		}

		// at this point we know that joinVariables.size() == 3

		if ( ! c1 || ! c2 || ! c3 ) {
			return findSolutionMappingsLastResort(var1, value1, var2, value2, var3, value3);
		}

		// at this point we know that joinVariables consists of exactly the three given variables

		final List<Node> valKeyL = new ArrayList<>( indexVariables.size() );
		for ( final Var v : indexVariables ) {
			if( v.equals(var1) ) {
				valKeyL.add(value1);
			}
			else if( v.equals(var2) ) {
				valKeyL.add(value2);
			}
			else {
				valKeyL.add(value3);
			}
		}

		return returnLookupResultOrEmptyList(valKeyL);
	}

	/**
	 * Returns {@code true} if the given solution is defined for all
	 * index variables ({@link #indexVariables}).
	 */
	protected boolean hasAllIndexVariables( final SolutionMapping sm ){
		final Binding solMapBinding = sm.asJenaBinding();

		for ( final Var v : indexVariables ) {
			if ( ! solMapBinding.contains(v) ) return false;
		}

		return true;
	}

	/**
	 * Returns a list consisting of the RDF terms that the given solution
	 * mapping has for the index variables, in the order of the variables
	 * in which these variables are listed in {@link #indexVariables}. If
	 * the given solution mapping is undefined for one (or more) of the
	 * index variables, then {@code null} is returned.
	 */
	protected List<Node> getVarKeys( final SolutionMapping sm ){
		final Binding solMapBinding = sm.asJenaBinding();

		final List<Node> valKeys = new ArrayList<>( indexVariables.size() );
		for ( final Var v : indexVariables ) {
			final Node n = solMapBinding.get(v);
			if ( n == null ){
				return null;
			}
			valKeys.add(n);
		}

		return valKeys;
	}

	protected Iterable<SolutionMapping> returnLookupResultOrEmptyList( final List<Node> indexKey ) {
		final List<SolutionMapping> solMapList = map.get(indexKey);
		
		// Return an empty list if the index look-up was unsuccessful.
		if ( solMapList == null ) {
			return List.of();
		}

		return solMapList;
	}

}
