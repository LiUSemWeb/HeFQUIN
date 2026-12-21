package se.liu.ida.hefquin.engine.queryproc.impl.poptimizer.rules;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Set;

import org.apache.jena.sparql.core.Var;
import org.apache.jena.sparql.expr.E_IsIRI;
import org.apache.jena.sparql.expr.ExprVar;
import org.junit.Test;

import se.liu.ida.hefquin.base.query.impl.TriplePatternImpl;
import se.liu.ida.hefquin.engine.EngineTestBase;
import se.liu.ida.hefquin.engine.queryplan.info.QueryPlanningInfo;
import se.liu.ida.hefquin.engine.queryplan.logical.impl.LogicalOpFilter;
import se.liu.ida.hefquin.engine.queryplan.logical.impl.LogicalOpProject;
import se.liu.ida.hefquin.engine.queryplan.logical.impl.LogicalOpRequest;
import se.liu.ida.hefquin.engine.queryplan.physical.PhysicalPlan;
import se.liu.ida.hefquin.engine.queryplan.physical.UnaryPhysicalOp;
import se.liu.ida.hefquin.engine.queryplan.physical.impl.PhysicalOpFilter;
import se.liu.ida.hefquin.engine.queryplan.physical.impl.PhysicalOpProject;
import se.liu.ida.hefquin.engine.queryplan.physical.impl.PhysicalOpRequest;
import se.liu.ida.hefquin.engine.queryplan.utils.PhysicalPlanFactory;
import se.liu.ida.hefquin.federation.access.impl.req.SPARQLRequestImpl;

public class ProjectMergingTest extends EngineTestBase
{
	protected static final Var v1 = Var.alloc("v1");
	protected static final Var v2 = Var.alloc("v2");
	protected static final Var v3 = Var.alloc("v3");

	@Test
	public void mergeTwoProjects() {
		final PhysicalPlan reqPlan = createRequestPlan();
		final PhysicalPlan lower = createProjectPlan( reqPlan, Set.of(v1, v2), false );
		final PhysicalPlan upper = createProjectPlan( lower, Set.of(v1, v3), false );

		final PhysicalPlan result = new ProjectMerging().apply(upper);

		assertMergedProject( result, Set.of(v1), false );
		assertTrue( result.getSubPlan(0).isSamePlan(reqPlan) );
	}

	@Test
	public void mergeChainOfThreeProjects() {
		final PhysicalPlan reqPlan = createRequestPlan();
		final PhysicalPlan p1 = createProjectPlan( reqPlan, Set.of(v1, v2, v3), true );
		final PhysicalPlan p2 = createProjectPlan( p1, Set.of(v1, v2), true );
		final PhysicalPlan p3 = createProjectPlan( p2, Set.of(v1), true );

		final PhysicalPlan result = new ProjectMerging().apply(p3);

		assertMergedProject( result, Set.of(v1), true );
		assertTrue( result.getSubPlan(0).isSamePlan(reqPlan) );
	}

	@Test
	public void mergedProjectTakesMayReduceFromUpperProject() {
		final PhysicalPlan reqPlan = createRequestPlan();
		final PhysicalPlan lower1 = createProjectPlan( reqPlan, Set.of(v1, v2), true );
		final PhysicalPlan upper1 = createProjectPlan( lower1, Set.of(v1), false );
		assertMergedProject( new ProjectMerging().apply(upper1), Set.of(v1), false );

		final PhysicalPlan lower2 = createProjectPlan( reqPlan, Set.of(v1, v2), false );
		final PhysicalPlan upper2 = createProjectPlan( lower2, Set.of(v1), true );
		assertMergedProject( new ProjectMerging().apply(upper2), Set.of(v1), true );
	}

	@Test
	public void mergeProjectsInSubPlan() {
		final PhysicalPlan reqPlan = createRequestPlan();
		final PhysicalPlan lower = createProjectPlan( reqPlan, Set.of(v1, v2), false );
		final PhysicalPlan upper = createProjectPlan( lower, Set.of(v1), false );
		final PhysicalPlan filterPlan = createFilterPlan(upper);

		final PhysicalPlan result = new ProjectMerging().apply(filterPlan);

		assertTrue( result.getRootOperator() instanceof PhysicalOpFilter );

		final PhysicalPlan subPlan = result.getSubPlan(0);
		assertMergedProject( subPlan, Set.of(v1), false );
		assertTrue( subPlan.getSubPlan(0).isSamePlan(reqPlan) );
	}

	@Test
	public void keepProjectsThatAreNotStacked() {
		final PhysicalPlan lower = createProjectPlan( createRequestPlan(), Set.of(v1, v2), false );
		final PhysicalPlan filterPlan = createFilterPlan(lower);
		final PhysicalPlan upper = createProjectPlan( filterPlan, Set.of(v1), false );

		final PhysicalPlan result = new ProjectMerging().apply(upper);

		assertTrue( result.isSamePlan(upper) );
	}


	// ------- helpers -------

	protected static void assertMergedProject( final PhysicalPlan plan,
	                                           final Set<Var> expectedVars,
	                                           final boolean expectedMayReduce ) {
		assertTrue( plan.getRootOperator() instanceof PhysicalOpProject );
		final LogicalOpProject lop = ( (PhysicalOpProject) plan.getRootOperator() ).getLogicalOperator();
		assertEquals( expectedVars, lop.getVariables() );
		assertEquals( expectedMayReduce, lop.mayReduce() );
	}

	protected static PhysicalPlan createRequestPlan() {
		final TriplePatternImpl tp = new TriplePatternImpl(v1, v2, v3);
		final LogicalOpRequest<?, ?> reqOp = new LogicalOpRequest<>(
				new SPARQLEndpointForTest(), false,
				new SPARQLRequestImpl( tp ) );
		return PhysicalPlanFactory.createPlan( PhysicalOpRequest.getFactory().create(reqOp), (QueryPlanningInfo) null );
	}

	protected static PhysicalPlan createProjectPlan( final PhysicalPlan subPlan,
	                                                 final Set<Var> vars,
	                                                 final boolean mayReduce ) {
		final UnaryPhysicalOp pop = PhysicalOpProject.getFactory().create( new LogicalOpProject(vars, mayReduce) );
		return PhysicalPlanFactory.createPlan(pop, subPlan);
	}

	protected static PhysicalPlan createFilterPlan( final PhysicalPlan subPlan ) {
		final LogicalOpFilter filter = new LogicalOpFilter(new E_IsIRI( new ExprVar(v1)), false );
		final UnaryPhysicalOp pop = PhysicalOpFilter.getFactory().create(filter);
		return PhysicalPlanFactory.createPlan(pop, subPlan);
	}
}
