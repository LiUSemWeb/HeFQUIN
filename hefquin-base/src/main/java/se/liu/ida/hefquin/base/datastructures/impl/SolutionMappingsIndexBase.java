package se.liu.ida.hefquin.base.datastructures.impl;

import java.util.Collection;

import org.apache.jena.graph.Node;
import org.apache.jena.sparql.core.Var;

import se.liu.ida.hefquin.base.data.SolutionMapping;
import se.liu.ida.hefquin.base.data.utils.FilteringIteratorForSolMaps_OneVarBinding;
import se.liu.ida.hefquin.base.data.utils.FilteringIteratorForSolMaps_ThreeVarsBindings;
import se.liu.ida.hefquin.base.data.utils.FilteringIteratorForSolMaps_TwoVarsBindings;
import se.liu.ida.hefquin.base.datastructures.SolutionMappingsIndex;
import se.liu.ida.hefquin.base.utils.Stats;

public abstract class SolutionMappingsIndexBase implements SolutionMappingsIndex
{
	private int size = 0;

	@Override
	public Stats getStats() {
		// TODO
		return null;
	}

	@Override
	public void resetStats() {
		// TODO
	}

	@Override
	public final int size() {
		return size;
	}

	@Override
	public final boolean isEmpty() {
		return size == 0;
	}

	@Override
	public boolean containsAll( final Collection<?> c ) {
		if ( size == 0 && ! c.isEmpty() )
			return false;

		for ( final Object o : c ) {
			if ( ! contains(o) ) return false;
		}

		return true;
	}

	@Override
	public final boolean addAll( final Collection<? extends SolutionMapping> c ) {
		boolean changed = false;
		for ( final SolutionMapping sm : c ) {
			changed = add(sm) || changed;
		}

		return changed;
	}

	@Override
	public final boolean add( final SolutionMapping sm ) {
		final boolean added = _add(sm);

		if ( added ) size++;

		return added;
	}

	protected abstract boolean _add( SolutionMapping e );

	@Override
	public final void clear() {
		_clear();
		size = 0;
	}

	protected abstract void _clear();

	@Override
	public final boolean removeAll( final Collection<?> c ) {
		boolean changed = false;
		for ( final Object o : c ) {
			changed = remove(o) || changed;
		}

		return changed;
	}

	@Override
	public final boolean remove( final Object o ) {
		if ( o instanceof SolutionMapping sm ) {
			final boolean removed = _remove(sm);
			if ( removed ) size--;
			return removed;
		}
		else
			return false;
	}

	protected boolean _remove( final SolutionMapping sm ) {
		throw new UnsupportedOperationException();
	}

	@Override
	public final boolean retainAll( final Collection<?> c ) {
		throw new UnsupportedOperationException();
	}

	@Override
	public Object[] toArray() {
		throw new UnsupportedOperationException();
	}

	@Override
	public <T> T[] toArray(T[] a) {
		throw new UnsupportedOperationException();
	}

	/**
	 * Wraps a {@link SolutionMappingsIterableWithOneVarFilter}
	 * around the output of {@link #getAllSolutionMappings()}.
	 */
	protected Iterable<SolutionMapping> findSolutionMappingsLastResort(
			final Var var, final Node value )
	{
		final Iterable<SolutionMapping> it = getAllSolutionMappings();
		return FilteringIteratorForSolMaps_OneVarBinding.createAsIterable(it, var, value);
	}

	/**
	 * Wraps a {@link SolutionMappingsIterableWithTwoVarsFilter}
	 * around the output of {@link #getAllSolutionMappings()}.
	 */
	protected Iterable<SolutionMapping> findSolutionMappingsLastResort(
			final Var var1, final Node value1,
			final Var var2, final Node value2 )
	{
		final Iterable<SolutionMapping> it = getAllSolutionMappings();
		return FilteringIteratorForSolMaps_TwoVarsBindings.createAsIterable(it, var1, value1, var2, value2);
	}

	/**
	 * Wraps a {@link SolutionMappingsIterableWithThreeVarsFilter}
	 * around the output of {@link #getAllSolutionMappings()}.
	 */
	protected Iterable<SolutionMapping> findSolutionMappingsLastResort(
			final Var var1, final Node value1,
			final Var var2, final Node value2,
			final Var var3, final Node value3 )
	{
		final Iterable<SolutionMapping> it = getAllSolutionMappings();
		return FilteringIteratorForSolMaps_ThreeVarsBindings.createAsIterable(it, var1, value1, var2, value2, var3, value3);
	}

}
