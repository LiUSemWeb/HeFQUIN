package se.liu.ida.hefquin.engine;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

import org.apache.jena.graph.Node;
import org.apache.jena.query.Query;
import org.apache.jena.sparql.core.Var;
import org.apache.jena.sparql.engine.binding.Binding;
import org.apache.jena.sparql.engine.binding.BindingLib;
import org.apache.jena.sparql.expr.ExprTransform;
import org.apache.jena.sparql.expr.ExprTransformCopy;
import org.apache.jena.sparql.expr.NodeValue;
import org.apache.jena.sparql.syntax.Element;
import org.apache.jena.sparql.syntax.ElementBind;
import org.apache.jena.sparql.syntax.ElementData;
import org.apache.jena.sparql.syntax.ElementGroup;
import org.apache.jena.sparql.syntax.ElementOptional;
import org.apache.jena.sparql.syntax.ElementService;
import org.apache.jena.sparql.syntax.ElementSubQuery;
import org.apache.jena.sparql.syntax.ElementUnion;
import org.apache.jena.sparql.syntax.ElementVisitor;
import org.apache.jena.sparql.syntax.ElementVisitorBase;
import org.apache.jena.sparql.syntax.ElementWalker;
import org.apache.jena.sparql.syntax.syntaxtransform.ElementTransform;
import org.apache.jena.sparql.syntax.syntaxtransform.ElementTransformCopyBase;
import org.apache.jena.sparql.syntax.syntaxtransform.ElementTransformer;

import se.liu.ida.hefquin.jenaext.PatternVarsAll;
import se.liu.ida.hefquin.jenaext.sparql.syntax.ElementServiceWithValues;
import se.liu.ida.hefquin.jenaext.sparql.syntax.ElementUtils;
import se.liu.ida.hefquin.jenaext.sparql.syntax.syntaxtransform.ExtendedElementTransformCleanGroupsOfOne;

/**
 * Queries with a WHERE clause of a form such as the following one need to be
 * rewritten, which is what this class does.
 *
 * <pre>
 * PREFIX ex: <http://example.org/>
 *
 * SELECT * WHERE {
 *   VALUES (?s1 ?s2) {
 *     (ex:endpoint1 ex:endpoint2)
 *     (ex:endpoint1 ex:endpoint3)
 *   }
 *   SERVICE ?s1 { .. some pattern (that neither mentions ?s1 nor ?2) .. }
 *   SERVICE ?s2 { .. also some pattern (that also doesn't mention ?s1 or ?2) .. }
 * }
 * </pre>
 *
 * The rewriting that is applied to such query patterns is to apply the
 * solution mappings of the VALUES clause to the SERVICE clauses and, then
 * remove the VALUES clause. If the VALUES clause contains multiple solution
 * mappings (as in the example above), than the group of SERVICE clauses is
 * copied for each of these solution mappings, and the resulting groups are
 * combined via UNION. Additionally, in any of the two cases (just one solution
 * mapping in the VALUES clause or multiple), BIND clauses are appended to still
 * capture the bindings for the variables of the VALUES clause. For instance,
 * the result of rewriting the example query above is given as follows.
 *
 * <pre>
 * PREFIX ex: <http://example.org/>
 *
 * SELECT * WHERE {
 *   {
 *     SERVICE ex:endpoint1 { .. some pattern (that neither mentions ?s1 nor ?2) .. }
 *     SERVICE ex:endpoint2 { .. also some pattern (that also doesn't mention ?s1 or ?2) .. }
 *     BIND (?s1 AS ex:endpoint1)
 *     BIND (?s2 AS ex:endpoint2)
 *   }
 *   UNION
 *   {
 *     SERVICE ex:endpoint1 { .. some pattern (that neither mentions ?s1 nor ?2) .. }
 *     SERVICE ex:endpoint3 { .. also some pattern (that also doesn't mention ?s1 or ?2) .. }
 *     BIND (?s1 AS ex:endpoint1)
 *     BIND (?s2 AS ex:endpoint3)
 *   }
 * }
 * </pre>
 *
 * The VALUES clause may also be split up in the given queries, in order to
 * avoid a combinatorial blow-up of possible combinations. For instance, the
 * the initial example query above may also be provided in the following form
 * (which results in the same rewritten query).
 *
 * <pre>
 * PREFIX ex: <http://example.org/>
 *
 * SELECT * WHERE {
 *   VALUES ?s1 { ex:endpoint1 }
 *   VALUES ?s2 { ex:endpoint2  ex:endpoint3 }
 *   SERVICE ?s1 { .. some pattern (that neither mentions ?s1 nor ?2) .. }
 *   SERVICE ?s2 { .. also some pattern (that also doesn't mention ?s1 or ?2) .. }
 * }
 * </pre>
 *
 * When using multiple VALUES clauses, it is not even necessary to place all
 * of them at the beginning of the WHERE clause. Instead, some of them may be
 * moved closer to the SERVICE clause(s) in which the variables of a VALUES
 * clause are used as the service variable. For instance, the initial example
 * query above may also be provided in the following form (but, then, the
 * rewritten version looks different, as discussed below).
 *
 * <pre>
 * PREFIX ex: <http://example.org/>
 *
 * SELECT * WHERE {
 *   VALUES ?s1 { ex:endpoint1 }
 *   SERVICE ?s1 { .. some pattern (that neither mentions ?s1 nor ?2) .. }
 *   VALUES ?s2 { ex:endpoint2  ex:endpoint3 }
 *   SERVICE ?s2 { .. also some pattern (that also doesn't mention ?s1 or ?2) .. }
 * }
 * </pre>
 *
 * However, queries given in this form (with VALUES clauses in between other
 * patterns) are treated slightly different by the rewriting algorithm in this
 * class. That is, every VALUES clause that follows some other patterns (such
 * as the VALUES clause with variable <code>?s2</code> in the previous example)
 * is considered to end the scope of rewriting based on the previous VALUES
 * clause(s) and to start a new rewriting scope. The rewritten parts from the
 * different rewriting scopes are joined together in the resulting rewritten
 * query. For instance, for the previous example query, the result looks as
 * follows.
 *
 * <pre>
 * PREFIX ex: <http://example.org/>
 *
 * SELECT * WHERE {
 *   {
 *     SERVICE ex:endpoint1 { .. some pattern (that neither mentions ?s1 nor ?2) .. }
 *     BIND (?s1 AS ex:endpoint1)
 *   }
 *   {
 *     SERVICE ex:endpoint2 { .. also some pattern (that also doesn't mention ?s1 or ?2) .. }
 *     BIND (?s2 AS ex:endpoint2)
 *   }
 *   UNION
 *   {
 *     SERVICE ex:endpoint3 { .. also some pattern (that also doesn't mention ?s1 or ?2) .. }
 *     BIND (?s2 AS ex:endpoint3)
 *   }
 * }
 * </pre>
 *
 * Notice that this resulting query differs from the one obtained for the
 * cases in which the VALUES clauses are all at the beginning of the given
 * query. Here, each rewriting scope results in its own UNION group (instead
 * of just one big UNION group for everything together). Yet, since the input
 * queries are semantically equivalent, the same also hold for the two resulting
 * queries.
 *
 * The approach to consider different rewriting scopes introduces a limitation:
 * It does not support SERVICE clauses with a variable that is not bound by the
 * VALUES clause(s) that come closest before the SERVICE clause. Hence, HeFQUIN
 * cannot support queries with such SERVICE clauses.
 */
public class ValuesServiceQueryResolver
{
	// Set to false to disable the use of multi-request operators,
	// which should be done only for testing/evaluation purposes.
	protected static final boolean useMultiRequestOperators = true;

	protected static final ElementTransform elmtTransformCleanGroups = new ExtendedElementTransformCleanGroupsOfOne();

	// Needed to avoid a NullPointerException somewhere within Jena.
	protected static final ExprTransform exprTransformCopy = new ExprTransformCopy();

	/**
	 * If the WHERE clause of the given query is of a form that should be
	 * rewritten, then this method replaces the WHERE clause of the query
	 * by the rewritten one. Otherwise, the WHERE clause of the query is
	 * not changed.
	 *
	 * @throws UnsupportedQueryException if the WHERE clause of the
	 * given query uses VALUES clauses and SERVICE clauses in a way
	 * that is currently not supported.
	 *
	 * @throws IllegalQueryException if the WHERE clause of the given
	 * query uses VALUES clauses in an incorrect way.
	 */
	public static void expandValuesPlusServicePattern( final Query q )
			throws UnsupportedQueryException, IllegalQueryException
	{
		final Element elmt = q.getQueryPattern();

		// We are not expecting the query pattern to be anything else than
		// a group graph pattern, a union pattern, or a subquery.
		if (    ! (elmt instanceof ElementGroup)
		     && ! (elmt instanceof ElementUnion)
		     && ! (elmt instanceof ElementSubQuery) )
			throw new UnsupportedOperationException("Unsupported type of query pattern: " + elmt.getClass().getName() );

		// Attempt to rewrite the query pattern.
		final Element resultingElmt;
		try {
			resultingElmt = expandValuesPlusServicePattern(elmt);
		}
		catch ( final MyUnsupportedQueryException e ) {
			throw new UnsupportedQueryException( q, e.getMessage(), e );
		}
		catch ( final MyIllegalQueryException e ) {
			throw new IllegalQueryException( q, e.getMessage(), e );
		}

		// Change the query pattern of the given query to the rewritten one.
		q.setQueryPattern(resultingElmt);
	}

	protected static Element expandValuesPlusServicePattern( final Element elmt )
			throws MyUnsupportedQueryException, MyIllegalQueryException
	{
		if ( elmt instanceof ElementGroup eg )
			return expandValuesPlusServicePattern(eg);

		if ( elmt instanceof ElementUnion eu )
			return expandValuesPlusServicePattern(eu);

		if ( elmt instanceof ElementSubQuery sq )
			return expandValuesPlusServicePattern(sq);

		if ( elmt instanceof ElementOptional eo )
			return expandValuesPlusServicePattern(eo);

		// TODO: Expand the algorithm.
		// We may have combinations of VALUES & SERVICE also within some
		// sub-pattern (e.g., within an OPTIONAL).

		return elmt;
	}

	protected static ElementOptional expandValuesPlusServicePattern( final ElementOptional eo )
			throws MyUnsupportedQueryException, MyIllegalQueryException
	{
		final Element newOpt = expandValuesPlusServicePattern( eo.getOptionalElement() );

		if ( eo.getOptionalElement().equals(newOpt) )
			return eo;
		else
			return new ElementOptional(newOpt);
	}

	protected static ElementSubQuery expandValuesPlusServicePattern( final ElementSubQuery sq )
			throws MyUnsupportedQueryException, MyIllegalQueryException
	{
		try {
			expandValuesPlusServicePattern( sq.getQuery() );
		}
		catch ( final UnsupportedQueryException e ) {
			throw new MyUnsupportedQueryException( e.getMessage() );
		}
		catch ( final IllegalQueryException e ) {
			throw new MyIllegalQueryException( e.getMessage() );
		}

		return sq;
	}

	protected static ElementUnion expandValuesPlusServicePattern( final ElementUnion eu )
			throws MyUnsupportedQueryException, MyIllegalQueryException
	{
		final ElementUnion result = new ElementUnion();

		// Populate the new ElementUnion while keeping track of changes.
		boolean changed = false;
		for ( final Element elmt : eu.getElements() ) {
			final Element elmt2 = expandValuesPlusServicePattern(elmt);
			result.addElement(elmt2);
			if ( ! elmt.equals(elmt2) ) changed = true;
		}

		return changed ? result : eu;
	}

	/**
	 * Rewrites the given group graph pattern (if needed). Returns the given
	 * group graph pattern itself if it turns out that nothing needs to be
	 * rewritten, which is the case if there is no VALUES clause in the given
	 * pattern or there is a VALUES clause but only as the very last element
	 * of the pattern.
	 *
	 * @throws MyIllegalQueryException if the given pattern contains two
	 * VALUES clauses whose sets of variables are not disjoint.
	 *
	 * @throws MyUnsupportedQueryException if the given pattern contains
	 * VALUES clauses and SERVICE clauses that are used in a way that is
	 * currently not supported.
	 */
	protected static Element expandValuesPlusServicePattern( final ElementGroup eg )
			throws MyUnsupportedQueryException, MyIllegalQueryException
	{
		// First, recurse into every element of the group pattern.
		final ElementGroup egTmp = new ElementGroup();
		boolean changes = false;
		for ( final Element elmt : eg.getElements() ) {
			final Element elmt2 = expandValuesPlusServicePattern(elmt);
			egTmp.addElement(elmt2);
			if ( ! elmt.equals(elmt2) ) changes = true;
		}

		final ElementGroup egNew = changes ? egTmp : eg;

		// Now, rewrite the group pattern itself.
		final List<Element> newElmts = expandValuesPlusServicePattern( egNew.getElements() );

		// If the attempt to rewrite the group pattern itself did not
		// result in any change (as indicated by a null value), there
		// is nothing more to be done here.
		if ( newElmts == null ) {
			return egNew;
		}

		// Safety check.
		assert newElmts.size() > 0;

		final Element result;
		if ( newElmts.size() == 1 ) {
			// If rewriting the elements of the query pattern resulted
			// in a single new element, use that element as the new
			// query pattern.
			result = newElmts.get(0);
		}
		else {
			// If rewriting the elements of the query pattern resulted
			// in multiple new elements, group them together as the new
			// query pattern.
			final ElementGroup newGroup = new ElementGroup();
			for ( final Element elmt : newElmts ) {
				newGroup.addElement(elmt);
			}
			result = newGroup;
		}

		// Finally, clean up groups of one in the new query pattern (if any).
		// Notice that 'exprTransformCopy' does not really do anything, but
		// it needs to be given to avoid a NullPointerException somewhere
		// within Jena.
		final Element cleanedUpResult = ElementTransformer.transform( result,
		                                                              elmtTransformCleanGroups,
		                                                              exprTransformCopy );
		return cleanedUpResult;
	}

	/**
	 * Rewrites the given list of query elements (if needed). Returns
	 * <code>null</code> if it turns out that nothing needs to be rewritten,
	 * which is the case if there is no VALUES clause in the given list or
	 * there is a VALUES clause but only as the very last element of the list.
	 *
	 * @throws MyIllegalQueryException if the given list contains two
	 * VALUES clauses whose sets of variables are not disjoint.
	 *
	 * @throws MyUnsupportedQueryException if the given list contains
	 * VALUES clauses and SERVICE clauses that are used in a way that is
	 * currently not supported.
	 */
	protected static List<Element> expandValuesPlusServicePattern( final List<Element> elmts )
			throws MyUnsupportedQueryException, MyIllegalQueryException
	{
		// Determine the position of the first VALUES clause in the given list.
		final int posFirstValuesClause = positionOfNextVALUES(elmts, 0);

		// If there is no VALUES clause in the list, then there is no need to
		// expand anything, which we indicate by returning null. Likewise, if
		// the first VALUES clause is actually the last element of the list,
		// then there is also no need to expand anything.
		if ( posFirstValuesClause == -1 || posFirstValuesClause == elmts.size()-1 )
			return null;

		// Rewrite the remaining query elements after the first VALUES clause
		// (by using the solution mappings of the VALUES clause as a basis).
		final ElementData valClause = (ElementData) elmts.get(posFirstValuesClause);
		final List<Element> rewrittenRemainder = expandValuesPlusServicePattern(elmts, valClause, posFirstValuesClause+1);

		// If the remaining query elements have not been changed, return null
		// to indicate that nothing has changed for the entire list of query
		// elements that was given to this function.
		if ( rewrittenRemainder == null ) {
			return null;
		}

		// If the remaining query elements have been changed and the first
		// VALUES clause (based on which they have been changed) is the first
		// element of the given list of query elements, then the result of
		// this function is the rewritten version of the remaining elements.
		if ( posFirstValuesClause == 0 ) {
			return rewrittenRemainder;
		}

		// At this point we have the case that the remaining query elements
		// have been changed and the first VALUES clause is *not* the first
		// element of the given list of query elements. In this case, the
		// result is a list that contains all the elements that the given
		// list contains before the first VALUE clause, ...
		final List<Element> newElmts = new ArrayList<>();
		for ( int i = 0; i < posFirstValuesClause; i++ ) {
			newElmts.add( elmts.get(i) );
		}
		// ... together with the rewritten version of the remaining elements.
		newElmts.addAll(rewrittenRemainder);
		return newElmts;
	}

	/**
	 * Rewrites the given list of query elements by using the solution
	 * mappings of the given VALUES clause as a basis, and starting only
	 * from the given position within the list (i.e., list elements that
	 * are at an earlier position in the list are ignored).
	 * May return <code>null</code>, namely in case that given position
	 * is the very last position of the list and there is another VALUES
	 * clause at that position.
	 *
	 * @throws MyIllegalQueryException if the given list contains two
	 * VALUES clauses whose sets of variables are not disjoint.
	 *
	 * @throws MyUnsupportedQueryException if the given list contains
	 * VALUES clauses and SERVICE clauses that are used in a way that is
	 * currently not supported.
	 */
	protected static List<Element> expandValuesPlusServicePattern( final List<Element> elmts,
	                                                               final ElementData valClause,
	                                                               final int startPos )
			throws MyUnsupportedQueryException, MyIllegalQueryException
	{
		// First, handle the case that the element at the given start
		// position is a VALUES clause as well.
		if ( elmts.get(startPos) instanceof ElementData valClause2 ) {
			// If the element at the given start position is a VALUES clause
			// but it is also the last element of the given list, then there
			// is nothing left to rewrite anymore, which we indicate by
			// returning null.
			if ( startPos + 1 == elmts.size() )
				return null;

			// Otherwise, merge that VALUES clause with the given VALUES clause
			// (by creating a cross-product of their respective sets of solution
			// mappings), and ...
			final ElementData mergedValClause = merge(valClause, valClause2);

			// ... call this function recursively with the merged VALUES clause.
			return expandValuesPlusServicePattern(elmts, mergedValClause, startPos+1);
		}

		// Check that none of the variables bound by the given VALUES clause is
		// mentioned anywhere else except as the variable of a SERVICE clause.
		//   i) collect all the variables mentioned anywhere else
		final Set<Var> collectedVars = new HashSet<>();
		final ElementVisitor varCollect = new PatternVarsVisitorWithoutServiceVars(collectedVars);
		for ( int i = startPos+1; i < elmts.size(); i++ ) {
			ElementWalker.walk( elmts.get(i), varCollect );
		}
		//   ii) and check that none of them is bound by the given VALUES clause
		for ( final Var v : valClause.getVars() ) {
			if ( collectedVars.contains(v) )
				throw new MyUnsupportedQueryException("HeFQUIN does not support VALUES clauses with variables that are mentioned anywhere else than as the variable of a SERVICE clause (which is not the case for variable ?" + v.getVarName() + ").");
		}

		// Determine the position of the next VALUES clause in the given
		// list, starting from the given start position + 1 (+ 1 because
		// the element at the start position is not a VALUES clause;
		// otherwise, we would have ended up in the if-block above).
		final int posNextValuesClause = positionOfNextVALUES(elmts, startPos+1);

		// Check that none of the elements in scope of the given VALUES clause
		// is, or contains, a SERVICE clause with a service variable that is not
		// one of the variables mentioned by the given VALUES clause.
		// (The scope ends either with the element before the next VALUES clause
		// or, if there is no next VALUES clause, with the last element of the
		// given list.)
		final int endOfScope = ( posNextValuesClause == -1 ) ? elmts.size()-1 : posNextValuesClause-1;
		final VisitorToCheckServiceVariables vis = new VisitorToCheckServiceVariables( valClause.getVars() );
		for ( int i = startPos; i <= endOfScope; i++ ) {
			ElementWalker.walk( elmts.get(i), vis );
			if ( vis.getDiscoveredVar() != null )
				throw new MyUnsupportedQueryException("HeFQUIN does not support SERVICE clauses with a variable that is not bound by the VALUES clause that comes closest before the SERVICE clause (which is not the case for variable ?" + vis.getDiscoveredVar().getVarName() + ").");
		}

		// Rewrite the elements that are in scope of the given VALUES clause
		// (by using the solution mappings of the VALUES clause as a basis).
		final List<Element> rewrittenValuesScope = rewrite( elmts,
		                                                    startPos,
		                                                    endOfScope,
		                                                    valClause );

		// Create the resulting list of elements, for which we need to consider
		// two cases: either there is no next VALUES clause or there is.
		final List<Element> result;
		if ( posNextValuesClause == -1 ) {
			// If there is no next VALUES clause, the result is a singleton
			// list that contains the element obtained by rewriting the
			// elements that are in scope of the given VALUES clause.
			result = rewrittenValuesScope;
		}
		else {
			// If there is a next VALUES clause, the result is a list whose
			// first element is the element obtained by rewriting the elements
			// that are in scope of the given VALUES clause, followed by the
			// list of elements obtained by calling this function recursively
			// for the next VALUES clause.
			result = expandValuesPlusServicePattern( elmts,
			                                         (ElementData) elmts.get(posNextValuesClause),
			                                         posNextValuesClause+1 );
			result.addAll(0, rewrittenValuesScope);
		}

		return result;
	}

	/**
	 * Determines the position of the next VALUES clause in the given
	 * list of query elements, starting from the given position (i.e.,
	 * the first element that this function considers is the element at
	 * the given position). If there is no VALUES clause in the given
	 * list from the given position until the end of the list, then this
	 * function returns -1.
	 */
	protected static int positionOfNextVALUES( final List<Element> elmts,
	                                           final int startPos ) {
		// We simply iterate over the list, starting from the
		// given position, until we find a VALUES clause.
		int i = startPos - 1;
		while( ++i < elmts.size() ) {
			if ( elmts.get(i) instanceof ElementData )
				// VALUES clause found. Return the position of it.
				return i;
		}

		// No VALUES clause found.
		return -1;
	}

	/**
	 * Merges the two given VALUES clauses into a single one by creating
	 * a cross-product of their respective sets of solution mappings.
	 *
	 * @throws MyIllegalQueryException if the sets of variables of the two
	 * given VALUES clauses are not disjoint.
	 */
	protected static ElementData merge( final ElementData valClause1,
	                                    final ElementData valClause2 )
			throws MyIllegalQueryException
	{
		// Check that the sets of variables of the two given VALUES clauses
		// are not disjoint. If that is not the case, throw an exception,
		// mentioning one of the violating variables as an example to let
		// the user know what exactly needs to be fixed in their query.
		if ( ! Collections.disjoint(valClause1.getVars(), valClause2.getVars()) ) {
			for ( final Var v : valClause1.getVars() ) {
				if ( valClause2.getVars().contains(v) )
					throw new MyIllegalQueryException("The same variable(s) are defined in different VALUES clauses (e.g., ?" + v.getVarName()+ ")");
			}
		}

		// Create the list of variables for the resulting VALUES clause, which
		// contains all variables of both of the two given VALUES clauses.
		final List<Var> allVars = new ArrayList<>();
		allVars.addAll( valClause1.getVars() );
		allVars.addAll( valClause2.getVars() );

		// Create the set of solution mappings for the resulting VALUES clause,
		// which is the cross-product of the sets of solution mappings of the
		// two given VALUES clauses.
		final List<Binding> mergedSolMaps = new ArrayList<>();
		for ( final Binding b1 : valClause1.getRows() )
			for ( final Binding b2 : valClause2.getRows() )
				mergedSolMaps.add( BindingLib.merge(b1,b2) );

		return new ElementData(allVars, mergedSolMaps);
	}

	/**
	 * Rewrites the query elements of the given list based on the solution
	 * mappings of the given VALUES clause, but considering only the list
	 * elements from the given start position until (and including) the given
	 * end position. Assumes that none of these elements is a VALUES clause.
	 */
	protected static List<Element> rewrite( final List<Element> elmts,
	                                        final int startPos,
	                                        final int endPos,
	                                        final ElementData valClause ) {
		// First, we handle the special case in which the given
		// VALUES clause contains only one solution mapping. In
		// this case, we simply rewrite the relevant list elements
		// based on that solution mapping and are done. We do not
		// use the multi-request operator in this case.
		if ( valClause.getRows().size() == 1 ) {
			final Binding firstRow = valClause.getRows().get(0);
			return rewrite( elmts, startPos, endPos, firstRow, valClause.getVars() );
		}

		// Now we check whether we can use the multi-request operator.
		// For the moment, we use it only if the given VALUES clause
		// is a single column table. Additionally, we assume that the
		// relevant list elements include only one SERVICE clause that
		// has a variable as service node, where this variable must be
		// the one assigned by the VALUES clause.
		// Singleton groups containing a SERVICE clause are also supported.
		if ( useMultiRequestOperators && valClause.getVars().size() == 1 ) {
			final List<Element> result = new ArrayList<>( endPos - startPos + 1 );
			boolean foundServiceWithVariable = false;
			for ( int i = startPos; i <= endPos; i++ ) {
				final Element eOld;

				if(    elmts.get(i) instanceof ElementGroup eg
				    && eg.size() == 1 ) {
						eOld = eg.getElements().get(0);
				} else {
					eOld = elmts.get(i);
				}

				if (    eOld instanceof ElementService oldServiceClause
				     && oldServiceClause.getServiceNode().isVariable() )
				{
					final Var var = Var.alloc( oldServiceClause.getServiceNode() );
					if ( ! valClause.getVars().contains(var) )
						throw new MyIllegalQueryException("There is a SERVICE clause with a variable (" + var.toString() + ") that is not assigned by the previous VALUES clause.");

					if ( foundServiceWithVariable == true )
						throw new MyIllegalQueryException("There are two SERVICE clauses with a variable under the scope of the previous VALUES clause.");

					foundServiceWithVariable = true;

					final Set<Node> valuesForVar = new HashSet<>();
					final Iterator<Binding> it2 = valClause.getRows().iterator();
					while ( it2.hasNext() ) {
						final Node n = it2.next().get(var);
						if ( ! n.isURI() ) {
							final String typeNameForMsg = ( n.isLiteral() ) ? "literal" : n.getClass().getName();
							throw new MyIllegalQueryException("A VALUES clause can only assign IRIs to service variables. This is not the case for variable ?" + var.getName() + ", which is assigned a " + typeNameForMsg + " (" + n.toString()+ ").");
						}

						valuesForVar.add(n);
					}

					final Element rewritten = new ElementServiceWithValues( var,
					                                                        oldServiceClause.getElement(),
					                                                        oldServiceClause.getSilent(),
					                                                        valuesForVar );

					result.add(rewritten);
				}
				else {
					// Preserve the original element
					result.add( elmts.get(i) );
				}
			}

			return result;
		}

		// If the given VALUES clause contains more than one column/variable
		// and more than one row/solution mapping, then we need to combine
		// the rewritings obtained based on each of these solution mappings
		// into a UNION pattern. The rewriting created based on the first
		// solution mapping becomes the first part of this UNION pattern.
		final Iterator<Binding> it = valClause.getRows().iterator();
		final Binding firstRow = it.next();
		final List<Element> rewriteUsingFirstRow = rewrite( elmts,
		                                                    startPos,
		                                                    endPos,
		                                                    firstRow,
		                                                    valClause.getVars() );
		final ElementUnion eu = new ElementUnion();
		eu.addElement( ElementUtils.createElementGroupIfNeeded(rewriteUsingFirstRow) );

		// Iterate over the remaining solution mappings of the given VALUES
		// clause, rewrite the relevant list elements based on each of them,
		// and add each of the resulting rewritings as another part of the
		// UNION clause.
		while ( it.hasNext() ) {
			final List<Element> rewriteUsingNextRow = rewrite( elmts,
			                                                   startPos,
			                                                   endPos,
			                                                   it.next(),
			                                                   valClause.getVars() );
			eu.addElement( ElementUtils.createElementGroupIfNeeded(rewriteUsingNextRow) );
		}

		final List<Element> result = new ArrayList<>();
		result.add(eu);
		return result;
	}

	/**
	 * Rewrites the query elements of the given list based on the given
	 * solution mapping, but considering only the list elements from the
	 * given start position until (and including) the given end position.
	 * Assumes that none of these elements is a VALUES clause.
	 *
	 * The given list of variables is used to add BIND clauses; in particular,
	 * for every variable in this list, if the given solution mapping covers
	 * the variable, then a BIND clause is added that assigns the variable to
	 * the corresponding RDF term of the solution mapping.
	 */
	protected static List<Element> rewrite( final List<Element> elmts,
	                                        final int startPos,
	                                        final int endPos,
	                                        final Binding solmap,
	                                        final List<Var> varsForBind ) {
		// Initialization of the element transformer that changes the SERVICE
		// clauses and of the group pattern into which the potentially rewritten
		// query elements will be added.
		final ElementTransform transform = new MyElementTransform(solmap);
		final List<Element> newElmts = new ArrayList<>();

		// Iterate over the relevant elements of the given list of query elements.
		for ( int i = startPos; i <= endPos; i++ ) {
			// Apply the transformer to the current query element.
			final Element eOld = elmts.get(i);
			final Element eNew = ElementTransformer.transform(eOld, transform, exprTransformCopy);

			// If the new element is the empty group graph pattern, then the
			// transformer handled the special case of a SERVICE clause whose
			// service variable is not bound in the given solution mapping.
			// In this case, ...
			if ( eNew instanceof ElementGroup eNewGroup && eNewGroup.isEmpty() ) {
				// ... we do not need to add anything to the new group graph
				// pattern that we are populating here; i.e., we do not need
				// to do anything here.
			}
			else {
				// Otherwise, we add the new element to the new group graph pattern.
				newElmts.add(eNew);
			}
		}

		// Add BIND clauses for all bindings in the given VALUES row.
		for ( final Var v : varsForBind ) {
			final Node n = solmap.get(v);
			if ( n != null ) {
				final NodeValue nv = NodeValue.makeNode(n);
				newElmts.add( new ElementBind(v, nv) );
			}
		}

		return newElmts;
	}


	/**
	 * Collects all variables in a given {@link Element} except for
	 * variables that occur *only* as the variable of SERVICE clauses.
	 */
	protected static class PatternVarsVisitorWithoutServiceVars extends PatternVarsAll.MyPatternVarsVisitor {
		public PatternVarsVisitorWithoutServiceVars( final Collection<Var> s ) { super(s); }

		@Override
		public void visit( final ElementService e ) {
			// do nothing and, thus, explicitly ignore e.getServiceNode()
		}
	}

	/**
	 * This exception is used internally by this class. The function
	 * {@link ValuesServiceQueryResolver#expandValuesPlusServicePattern(Query)}
	 * changes it into an {@link UnsupportedQueryException} when caught.
	 */
	protected static class MyUnsupportedQueryException extends Exception {
		private static final long serialVersionUID = 8989008960497975684L;
		public MyUnsupportedQueryException( final String msg ) { super(msg); }
	}

	/**
	 * This exception is used internally by this class. The function
	 * {@link ValuesServiceQueryResolver#expandValuesPlusServicePattern(Query)}
	 * changes it into an {@link IllegalQueryException} when caught.
	 */
	protected static class MyIllegalQueryException extends RuntimeException {
		private static final long serialVersionUID = 2289002960497975684L;
		public MyIllegalQueryException( final String msg ) { super(msg); }
	}

	/**
	 * Checks for each visited SERVICE clause that has a service variable
	 * whether that variable is in a given list of permitted variables.
	 * If it comes across a service variable that is not in the list,
	 * then it remembers this variable, to be accessed via
	 * {@link VisitorToCheckServiceVariables#getDiscoveredVar()}.
	 */
	protected static class VisitorToCheckServiceVariables extends ElementVisitorBase {
		protected final List<Var> permittedVars;
		protected Var discoveredVar = null;

		/**
		 * Creates the visitor with the list of variables that are permitted
		 * as service variables.
		 */
		public VisitorToCheckServiceVariables( final List<Var> permittedVars ) {
			this.permittedVars = permittedVars;
		}

		@Override
		public void visit( final ElementService e ) {
			if ( e.getServiceNode().isVariable() ) {
				final Var v = Var.alloc( e.getServiceNode() );
				if ( ! permittedVars.contains(v) ) {
					discoveredVar = v;
				}
			}
		}

		/**
		 * The result may be <code>null</code>, indicating that all service
		 * variables that the visitor came across have been permitted ones.
		 */
		public Var getDiscoveredVar() {
			return discoveredVar;
		}
	}

	/**
	 * Transforms all SERVICE clauses that have a service variable by replacing
	 * this variable with the URI that a given solution mapping assigns to the
	 * variable. Throws an {@link MyIllegalQueryException} if the solution
	 * mapping assigns something else than a URI to such a service variable.
	 */
	protected static class MyElementTransform extends ElementTransformCopyBase {
		protected final Binding solmap;

		public MyElementTransform( final Binding solmap ) { this.solmap = solmap; }

		@Override
		public Element transform( final ElementService e, final Node sn, final Element inside ) {
			if ( ! sn.isVariable() ) return e;

			final Node newServiceNode = solmap.get( sn.getName() );
			if ( newServiceNode == null ) {
				// Special case: if the variable is unbound in the current row
				// of the VALUES clause, it means that the source assignment was
				// created for a query with OPTIONAL, the current SERVICE clause
				// is inside an OPTIONAL, and the current SERVICE clause is known
				// not to produce a compatible solution mapping.
				return new ElementGroup();
			}

			if ( ! newServiceNode.isURI() ) {
				final String typeNameForMsg = ( newServiceNode.isLiteral() ) ? "literal" : newServiceNode.getClass().getName();
				throw new MyIllegalQueryException("A VALUES clause can only assign IRIs to service variables. This is not the case for variable ?" + sn.getName() + ", which is assigned a " + typeNameForMsg + " (" + newServiceNode.toString()+ ").");
			}

			return new ElementService( newServiceNode, inside, e.getSilent() );
		}
	}

}
