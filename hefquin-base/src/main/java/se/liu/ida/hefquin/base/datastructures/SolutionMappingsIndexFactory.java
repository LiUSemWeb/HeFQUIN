package se.liu.ida.hefquin.base.datastructures;

import java.util.Iterator;
import java.util.Set;

import org.apache.jena.sparql.core.Var;

import se.liu.ida.hefquin.base.datastructures.impl.SolutionMappingsHashTable;
import se.liu.ida.hefquin.base.datastructures.impl.SolutionMappingsHashTableBasedOnOneVar;
import se.liu.ida.hefquin.base.datastructures.impl.SolutionMappingsHashTableBasedOnTwoVars;
import se.liu.ida.hefquin.base.datastructures.impl.SolutionMappingsIndexNoJoinVars;
import se.liu.ida.hefquin.base.datastructures.impl.SolutionMappingsIndexWithPostMatching;

public class SolutionMappingsIndexFactory
{
	/**
	 * Returns an index of solution mappings that can be used for joins.
	 * Hence, after populating this index with the solution mappings from
	 * one of the two input of the join, it is possible to use the method
	 * {@link SolutionMappingsIndex#getJoinPartners(se.liu.ida.hefquin.base.data.SolutionMapping)}
	 * to find all join partners for any solution mapping from the other
	 * of the two inputs.
	 *
	 * @param certainJoinVars - the (sub)set of the join variables that
	 *                          are certain input variables; i.e., these
	 *                          are the join variables that are guaranteed
	 *                          to be bound in every input solution mapping
	 *                          (from both inputs)
	 * @param allJoinVarsAreCertain - specifies whether all join variables are
	 *                                certain input variables; i.e., if this
	 *                                parameter is given as {@code true}, then
	 *                                the previous parameter (certainJoinVars)
	 *                                is assumed to be the complete set of
	 *                                join variables
	 * @param dropDuplicates - specifies whether the created index is meant
	 *                         to ignore duplicates when inserting solution
	 *                         mappings; i.e., if this parameter is given as
	 *                         {@code true}, then the index makes sure that it
	 *                         contains only a set of solution mappings, and
	 *                         with {@code false} it may contain a multiset
	 * @return the created index
	 */
	public static SolutionMappingsIndex create( final Set<Var> certainJoinVars,
	                                            final boolean allJoinVarsAreCertain,
	                                            final boolean dropDuplicates ) {
		// The core part of the index is built on the certain join variables.
		final SolutionMappingsIndex core;
		if ( certainJoinVars.size() == 0 ) {
			core = new SolutionMappingsIndexNoJoinVars(dropDuplicates);
		}
		else if ( certainJoinVars.size() == 1 ) {
			final Var v = certainJoinVars.iterator().next();
			core = new SolutionMappingsHashTableBasedOnOneVar(v, dropDuplicates);
		}
		else if ( certainJoinVars.size() == 2 ) {
			final Iterator<Var> it = certainJoinVars.iterator();
			final Var v1 = it.next();
			final Var v2 = it.next();
			core = new SolutionMappingsHashTableBasedOnTwoVars(v1, v2, dropDuplicates);
		}
		else {
			core = new SolutionMappingsHashTable(certainJoinVars, dropDuplicates);
		}

		// If not all join variables are certain input variables,
		// the index needs to be set up to use post-matching.
		if ( ! allJoinVarsAreCertain )
			return new SolutionMappingsIndexWithPostMatching(core);
		else
			return core;
	}
}
