package se.liu.ida.hefquin.engine.queryproc.impl.poptimizer.rules;

import java.util.HashSet;
import java.util.Set;

import org.apache.jena.sparql.core.Var;

import se.liu.ida.hefquin.engine.queryplan.logical.impl.LogicalOpProject;
import se.liu.ida.hefquin.engine.queryplan.physical.PhysicalOperator;
import se.liu.ida.hefquin.engine.queryplan.physical.PhysicalPlan;
import se.liu.ida.hefquin.engine.queryplan.physical.impl.PhysicalOpProject;
import se.liu.ida.hefquin.engine.queryplan.utils.PhysicalPlanFactory;
import se.liu.ida.hefquin.engine.queryproc.PhysicalOptimizationException;
import se.liu.ida.hefquin.engine.queryproc.QueryProcContext;
import se.liu.ida.hefquin.engine.queryproc.impl.poptimizer.RewritingRuleForPhysicalOptimization;

/**
 * A physical plan rewriting rule that merges stacked project operators.
 *
 * <p>A {@link PhysicalOpProject} whose input plan has another
 * {@link PhysicalOpProject} as its root operator is merged with that
 * operator into a single {@link PhysicalOpProject}. Arbitrarily long
 * chains of project operators are merged into a single one.
 *
 * <p>The variables of the merged operator are the intersection of the
 * variables of the two operators. The merged operator may reduce duplicates
 * if (and only if) the upper operator may reduce duplicates: If the upper
 * operator may not reduce duplicates, then retaining all duplicates is
 * always a correct result of the two operators together.
 * 
 * <p>The rule traverses the physical plan recursively and applies the
 * merging to every subplan.
 */
public class ProjectMerging implements RewritingRuleForPhysicalOptimization
{
	/**
	 * Applies this rewriting rule to the given physical plan.
	 *
	 * @param inputPlan the physical plan to rewrite
	 * @param ctxt the context for query processing
	 * @return the rewritten physical plan
	 * @throws PhysicalOptimizationException if an error occurs during optimization
	 */
	@Override
	public PhysicalPlan apply( final PhysicalPlan inputPlan,
	                           final QueryProcContext ctxt )
			throws PhysicalOptimizationException
	{
		return apply(inputPlan);
	}

	/**
	 * Recursively merges stacked project operators in the given physical plan.
	 *
	 * @param inputPlan the physical plan to rewrite
	 * @return the rewritten physical plan, or the given plan itself
	 *         if no change was made
	 */
	public PhysicalPlan apply( final PhysicalPlan inputPlan ) {
		final int numberOfSubPlans = inputPlan.numberOfSubPlans();
		if ( numberOfSubPlans == 0 ) {
			return inputPlan;
		}

		// Merge a project directly on top of another project into a single project.
		// The subplan is rewritten first so that chains of projects are merged as well.
		if ( inputPlan.getRootOperator() instanceof PhysicalOpProject upperProject ) {
			final PhysicalPlan oldSubPlan = inputPlan.getSubPlan(0);
			final PhysicalPlan subPlan = apply(oldSubPlan);
			if ( subPlan.getRootOperator() instanceof PhysicalOpProject lowerProject ) {
				final LogicalOpProject upperLop = upperProject.getLogicalOperator();
				final LogicalOpProject lowerLop = lowerProject.getLogicalOperator();

				// The subplan can be reused as the merged plan if the upper project
				// keeps all variables of the lower project, and both projects have
				// the same mayReduce setting.
				if (    upperLop.getVariables().containsAll( lowerLop.getVariables() )
				     && upperLop.mayReduce() == lowerLop.mayReduce() )
					return subPlan;

				return PhysicalPlanFactory.createPlan( merge(upperProject, lowerProject), null, subPlan.getSubPlan(0) );
			}
			else if ( subPlan.isSamePlan(oldSubPlan) ) {
				return inputPlan;
			}

			return PhysicalPlanFactory.createPlan(upperProject, null, subPlan);
		}

		// Apply the rewriting rule recursively to all of the subplans.
		final PhysicalPlan[] newSubPlans = new PhysicalPlan[numberOfSubPlans];
		boolean noChanges = true;
		for ( int i = 0; i < numberOfSubPlans; i++ ) {
			final PhysicalPlan oldSubPlan = inputPlan.getSubPlan(i);
			newSubPlans[i] = apply(oldSubPlan);
			if ( noChanges && ! newSubPlans[i].isSamePlan(oldSubPlan) ) {
				noChanges = false;
			}
		}
		
		if ( noChanges )
			return inputPlan;
		
		final PhysicalOperator rootOp = inputPlan.getRootOperator();
		return PhysicalPlanFactory.createPlan(rootOp, null, newSubPlans);
	}

	/**
	 * Merges an upper and a lower project operator into a single project operator.
	 *
	 * The resulting projection contains the intersection of the variables from
	 * both operators. It may reduce duplicates if and only if the upper project
	 * operator may reduce duplicates.
	 *
	 * @param upperProject the project operator that is applied last
	 * @param lowerProject the project operator that is applied first
	 * @return the merged project operator
	 */
	protected PhysicalOpProject merge( final PhysicalOpProject upperProject,
	                                   final PhysicalOpProject lowerProject ) {
		final LogicalOpProject upperLop = upperProject.getLogicalOperator();
		final LogicalOpProject lowerLop = lowerProject.getLogicalOperator();

		// If the lower project contains all variables of the upper project, then
		// the merged project is equal to the upper project, which can be reused.
		if ( lowerLop.getVariables().containsAll( upperLop.getVariables() ) )
			return upperProject;

		final Set<Var> vars = new HashSet<>( upperLop.getVariables() );
		vars.retainAll( lowerLop.getVariables() );

		final LogicalOpProject mergedLop = new LogicalOpProject( vars, upperLop.mayReduce() );
		return (PhysicalOpProject) PhysicalOpProject.getFactory().create(mergedLop);
	}
}
