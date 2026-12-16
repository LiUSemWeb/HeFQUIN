package se.liu.ida.hefquin.base.datastructures.impl;

import java.util.List;

import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.sparql.core.Var;

import se.liu.ida.hefquin.base.data.utils.SolutionMappingUtils;
import se.liu.ida.hefquin.base.datastructures.SolutionMappingsIndex;

/**
 * This is a class with helper functions for testing SolutionMappingsIndex
 */
public abstract class TestsForSolutionMappingsIndex
{
	final Var var1 = Var.alloc("v1");
	final Var var2 = Var.alloc("v2");
	final Var var3 = Var.alloc("v3");
	final Var var4 = Var.alloc("v4");

	final Node x1 = NodeFactory.createURI("http://example.org/x1");
	final Node x2 = NodeFactory.createURI("http://example.org/x2");
	final Node x3 = NodeFactory.createURI("http://example.org/x3");
	final Node y1 = NodeFactory.createURI("http://example.org/y1");
	final Node y2 = NodeFactory.createURI("http://example.org/y2");
	final Node y3 = NodeFactory.createURI("http://example.org/y3");
	final Node z1 = NodeFactory.createURI("http://example.org/z1");
	final Node z2 = NodeFactory.createURI("http://example.org/z2");
	final Node z3 = NodeFactory.createURI("http://example.org/z3");
	final Node p = NodeFactory.createURI("http://example.org/p");

	protected SolutionMappingsIndex createHashTableBasedOneVar( final boolean dropDuplicates )
	{
		final SolutionMappingsIndex idx = new SolutionMappingsHashTableBasedOnOneVar(
				var2, dropDuplicates);

		idx.add( SolutionMappingUtils.createSolutionMapping(var2, y1, var3, z1) );
		idx.add( SolutionMappingUtils.createSolutionMapping(var2, y1, var3, z2) );
		idx.add( SolutionMappingUtils.createSolutionMapping(var2, y2, var3, z3) );

		return idx;
	}

	protected SolutionMappingsIndex createHashTableBasedTwoVars( final boolean dropDuplicates )
	{
		final SolutionMappingsIndex idx = new SolutionMappingsHashTableBasedOnTwoVars(
				var1, var2, dropDuplicates);

		idx.add( SolutionMappingUtils.createSolutionMapping(
				var1, x1,
				var2, y1,
				var3, z1) );
		idx.add( SolutionMappingUtils.createSolutionMapping(
				var1, x1,
				var2, y1,
				var3, z2) );
		idx.add( SolutionMappingUtils.createSolutionMapping(
				var1, x2,
				var2, y2,
				var3, z2) );

		return idx;
	}

	protected SolutionMappingsIndex createHashTableBasedThreeVars( final boolean dropDuplicates )
	{
		final SolutionMappingsIndex idx = new SolutionMappingsHashTable(
				List.of(var1, var2, var3), dropDuplicates );

		idx.add( SolutionMappingUtils.createSolutionMapping(
				var1, x1,
				var2, y1,
				var3, z1) );
		idx.add( SolutionMappingUtils.createSolutionMapping(
				var1, x1,
				var2, y1,
				var3, z2) );
		idx.add( SolutionMappingUtils.createSolutionMapping(
				var1, x2,
				var2, y2,
				var3, z2) );

		return idx;
	}

}
