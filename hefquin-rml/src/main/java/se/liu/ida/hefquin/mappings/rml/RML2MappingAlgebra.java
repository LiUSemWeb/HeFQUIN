package se.liu.ida.hefquin.mappings.rml;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.jena.atlas.lib.Pair;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.rdf.model.Literal;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.RDFNode;
import org.apache.jena.rdf.model.Resource;
import org.apache.jena.rdf.model.Statement;
import org.apache.jena.rdf.model.StmtIterator;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.XSD;

import se.liu.ida.hefquin.jenaext.ModelUtils;
import se.liu.ida.hefquin.mappings.algebra.MappingOperator;
import se.liu.ida.hefquin.mappings.algebra.MappingRelation;
import se.liu.ida.hefquin.mappings.algebra.exprs.MappingExpression;
import se.liu.ida.hefquin.mappings.algebra.exprs.MappingExpressionFactory;
import se.liu.ida.hefquin.mappings.algebra.ops.MappingOpExtend;
import se.liu.ida.hefquin.mappings.algebra.ops.MappingOpJoin;
import se.liu.ida.hefquin.mappings.algebra.ops.extexprs.ExtendExprAttribute;
import se.liu.ida.hefquin.mappings.algebra.ops.extexprs.ExtendExprConstant;
import se.liu.ida.hefquin.mappings.algebra.ops.extexprs.ExtendExprFunction;
import se.liu.ida.hefquin.mappings.algebra.ops.extexprs.ExtendExpression;
import se.liu.ida.hefquin.mappings.algebra.ops.extfcts.ExtnFct_Concat;
import se.liu.ida.hefquin.mappings.algebra.ops.extfcts.ExtnFct_NewBNode;
import se.liu.ida.hefquin.mappings.algebra.ops.extfcts.ExtnFct_ToBNode;
import se.liu.ida.hefquin.mappings.algebra.ops.extfcts.ExtnFct_ToIRI;
import se.liu.ida.hefquin.mappings.algebra.ops.extfcts.ExtnFct_ToLiteral;
import se.liu.ida.hefquin.mappings.rml.vocabulary.RMLVocab;
import se.liu.ida.hefquin.mappings.sources.SourceReference;
import se.liu.ida.hefquin.mappings.sources.json.JsonPathQuery;
import se.liu.ida.hefquin.mappings.sources.json.MappingOpExtractJSON;
import se.liu.ida.hefquin.vocabulary.FDVocab;

/**
 * This class can be used to translate RML mappings into the mapping algebra.
 * <p>
 * The translation is implemented using the algorithms introduced in the
 * following research paper.
 * <p>
 * Sitt Min Oo and Olaf Hartig: "An Algebraic Foundation for Knowledge Graph
 * Construction." In Proceedings of the 22nd Extended Semantic Web Conference
 * (ESWC), 2025.
 */
public class RML2MappingAlgebra
{
	/**
	 * This implements lines 4-26 of Algorithm 1 of the paper.
	 *
	 * @param tm
	 * @param rmlDescription
	 * @param baseIRI
	 * @param mappingDir
	 * @return
	 * @throws RMLParserException
	 */
	public static MappingExpression convert( final Resource tm,
	                                         final Model rmlDescription,
	                                         final Node baseIRI,
	                                         final File mappingDir )
			throws RMLParserException
	{
		// lines 5-8 of Algorithm 1
		// (In contrast to Algorithm 1, we start by getting the term maps
		//  of the given triples map, because we can use these directly when
		//  extracting the queries in our implementation of Algorithm 2.
		//  Additionally, we also check for a possible parent triples map and
		// a possible graph map.)
		final Resource sm, pm, om, ptm, gm;
		try {
			sm = ModelUtils.getSingleMandatoryResourceProperty( tm, RMLVocab.subjectMap );
			final Resource pom = ModelUtils.getSingleMandatoryResourceProperty( tm, RMLVocab.predicateObjectMap );
			pm = ModelUtils.getSingleMandatoryResourceProperty( pom, RMLVocab.predicateMap );
			om = ModelUtils.getSingleMandatoryResourceProperty( pom, RMLVocab.objectMap );

			ptm = ModelUtils.getSingleOptionalResourceProperty( om, RMLVocab.parentTriplesMap );
			gm = ModelUtils.getSingleOptionalResourceProperty( sm, RMLVocab.graphMap );

		}
		catch ( final IllegalArgumentException e ) {
			throw new RMLParserException( e.getMessage() );
		}

		// line 4 of Algorithm 1
		final Set<String> queryStrings = extractQueries(tm, sm, pm, om);
		final Map<String, String> PwithStrings = createPwithStrings(queryStrings, "a");
		final Map<String, JsonPathQuery> P = createP(PwithStrings, tm);
		final MappingOperator extractOp = new MappingOpExtractJSON(
				createSourceReference(tm, mappingDir),
				checkSourceAndGetRootQuery(tm),
				P );
		MappingExpression expr = MappingExpressionFactory.create(extractOp);

		// data structure needed for the following steps
		// (maps query strings to attributes)
		final Map<String, String> reversePwithStrings = createReverseP(PwithStrings);

		// line 9 of Algorithm 1
		final ExtendExpression sExt = createExtendExpression( sm, baseIRI,
		                                                      reversePwithStrings );
		final MappingOperator extendOp1 = new MappingOpExtend( sExt, MappingRelation.sAttr );
		expr = MappingExpressionFactory.create(extendOp1, expr);

		// line 10 of Algorithm 1
		final ExtendExpression pExt = createExtendExpression( pm, baseIRI,
		                                                      reversePwithStrings );
		final MappingOperator extendOp2 = new MappingOpExtend( pExt, MappingRelation.pAttr );
		expr = MappingExpressionFactory.create(extendOp2, expr);

		// lines 11-22 of Algorithm 1
		if ( ptm != null ) {
			// lines 12-20 of Algorithm 1
			final Resource ptm_sm;
			try {
				ptm_sm = ModelUtils.getSingleMandatoryResourceProperty( ptm, RMLVocab.subjectMap );
			}
			catch ( final IllegalArgumentException e ) {
				throw new RMLParserException( e.getMessage() );
			}

			// - line 12
			final Set<String> queryStrings2 = extractQueries(ptm, ptm_sm, null, null);
			final Map<String, String> PwithStrings2 = createPwithStrings(queryStrings2, "b");
			final Map<String, JsonPathQuery> P2 = createP(PwithStrings2, ptm);
			final MappingOperator extractOp2 = new MappingOpExtractJSON(
					createSourceReference(ptm, mappingDir),
					checkSourceAndGetRootQuery(ptm),
					P2 );
			final MappingExpression expr2 = MappingExpressionFactory.create(extractOp2);

			// - line 13
			final List<Pair<String,String>> J = new ArrayList<>();

			// data structure needed for the following steps
			// (maps query strings to attributes)
			final Map<String, String> reversePwithStrings2 = createReverseP(PwithStrings2);

			// -line 14-17
			final StmtIterator itJC = om.listProperties( RMLVocab.joinCondition );
			while ( itJC.hasNext() ) {
				final RDFNode o = itJC.next().getObject();
				if ( ! o.isResource() )
					throw new RMLParserException("There is a triples map (" + tm.toString() + ") with an rml:joinCondition that is not a resource (IRI or bnode).");

				// - lines 15-16 (but adapted to the new version of RML where
				//                rml:child and rml:parent are only shortcuts)
				final Resource jc = o.asResource();
				final Resource jccm = ModelUtils.getSingleMandatoryResourceProperty( jc, RMLVocab.childMap );
				final Resource jcpm = ModelUtils.getSingleMandatoryResourceProperty( jc, RMLVocab.parentMap );

				final Literal c, p;
				try {
					c = ModelUtils.getSingleMandatoryLiteralProperty(jccm, RMLVocab.reference);
					p = ModelUtils.getSingleMandatoryLiteralProperty(jcpm, RMLVocab.reference);
				}
				catch ( final IllegalArgumentException e ) {
					throw new RMLParserException( e.getMessage() );
				}

				final String cAttr = reversePwithStrings.get( c.getLexicalForm() );
				final String pAttr = reversePwithStrings2.get( p.getLexicalForm() );

				if ( cAttr == null  )
					throw new IllegalArgumentException("No attribute for the following child-map query (which shouldn't happen): " + c.getLexicalForm() );
				if ( pAttr == null )
					throw new IllegalArgumentException("No attribute for the following parent-map query (which shouldn't happen): " + p.getLexicalForm() );

				// - line 17
				J.add( Pair.create(cAttr,pAttr) );
			}

			// - line 18
			expr = MappingExpressionFactory.create(
					new MappingOpJoin(J),
					expr, expr2 );

			// - line 19
			final Resource sptm;
			try {
				sptm = ModelUtils.getSingleMandatoryResourceProperty( ptm, RMLVocab.subjectMap );
			}
			catch ( final IllegalArgumentException e ) {
				throw new RMLParserException( e.getMessage() );
			}

			// - line 20
			final ExtendExpression oExt = createExtendExpression( sptm, baseIRI,
			                                                      reversePwithStrings2 );
			final MappingOperator extendOp3 = new MappingOpExtend( oExt, MappingRelation.oAttr );
			expr = MappingExpressionFactory.create(extendOp3, expr);
		}
		else  {
			// line 22 of Algorithm 1
			final ExtendExpression oExt = createExtendExpression( om, baseIRI,
			                                                      reversePwithStrings );
			final MappingOperator extendOp3 = new MappingOpExtend( oExt, MappingRelation.oAttr );
			expr = MappingExpressionFactory.create(extendOp3, expr);
		}

		// lines 23-26 of Algorithm 1
		if ( gm != null ) {
			// - line 24
			final ExtendExpression gExt = createExtendExpression( gm, baseIRI,
			                                                      reversePwithStrings );
			final MappingOperator extendOp4 = new MappingOpExtend( gExt, MappingRelation.gAttr );
			expr = MappingExpressionFactory.create(extendOp4, expr);
		}
		else {
			// - line 26
			final Node dfltGraphURI = RMLVocab.defaultGraph.asNode();
			final ExtendExpression gExt = new ExtendExprConstant(dfltGraphURI);
			final MappingOperator extendOp4 = new MappingOpExtend( gExt, MappingRelation.gAttr );
			expr = MappingExpressionFactory.create(extendOp4, expr);
		}

		return expr;
	}

	/**
	 * Checks that the logical source of the given triples map has
	 * rml:JSONPath as its reference formulation and obtains the
	 * root iterator query of the logical source.
	 *
	 * @param tm - assumed to represent an RML triples map
	 * @return JSONPath query created from the rml:iterator of the logical source
	 * @throws RMLParserException
	 */
	public static JsonPathQuery checkSourceAndGetRootQuery( final Resource tm )
			throws RMLParserException
	{
		// Get the rml:logicalSource of the given triples map.
		final Resource ls;
		try {
			ls = ModelUtils.getSingleMandatoryResourceProperty( tm, RMLVocab.logicalSource );
		}
		catch ( final Exception e ) {
			throw new RMLParserException("There is a triples map (" + tm.toString() + ") that does not have a logical source.", e);
		}

		// Get the rml:referenceFormulation of the logical source.
		final Resource rf;
		try {
			rf = ModelUtils.getSingleMandatoryResourceProperty( ls, RMLVocab.referenceFormulation );
		}
		catch ( final Exception e ) {
			throw new RMLParserException("There is a triples map (" + tm.toString() + ") whose logical source does not have a reference formulation.", e);
		}

		// Check that the reference formulation is rml:JSONPath.
		if ( ! rf.equals(RMLVocab.JSONPath) ) {
			throw new RMLParserException("There is a triples map (" + tm.toString() + ") whose logical source does not have JSONPath as reference formulation, but: " + rf.toString() );
		}

		// Now extract the root query from the logical source.
		final String rootQueryString;
		try {
			rootQueryString = ModelUtils.getSingleMandatoryProperty_XSDString( ls, RMLVocab.iterator );
		}
		catch ( final Exception e ) {
			throw new RMLParserException("There is a triples map (" + tm.toString() + ") whose logical source does not have an iterator.", e);
		}

		try {
			return new JsonPathQuery(rootQueryString);
		}
		catch ( final Exception e ) {
			throw new RMLParserException("There is a triples map (" + tm.toString() + ") whose logical source has an iterator (" + rootQueryString + ") that cannot be parsed into a JSONPath expression.", e);
		}
	}

	public static SourceReference createSourceReference( final Resource tm, final File mappingDir )
			throws RMLParserException
	{
		// Get the rml:logicalSource of the given triples map.
		final Resource ls;
		try {
			ls = ModelUtils.getSingleMandatoryResourceProperty( tm, RMLVocab.logicalSource );
		}
		catch ( final Exception e ) {
			throw new RMLParserException("There is a triples map (" + tm.toString() + ") that does not have a logical source.", e);
		}

		final Resource src;
		try {
			// As per the new version of RML, the object of every rml:source
			// triple must be a resource; it cannot be a literal anymore.
			src = ModelUtils.getSingleMandatoryResourceProperty( ls, RMLVocab.source );
		}
		catch ( final Exception e ) {
			throw new RMLParserException("There is a triples map (" + tm.toString() + ") whose logical source does not have an rm:source.", e);
		}

		if ( src.hasProperty( RDF.type, FDVocab.TemplateBasedInterface ) || src.hasProperty( RDF.type, FDVocab.FixedEndpointInterface ) )
			return new MySourceReference(src);
		else if ( src.hasProperty( RDF.type, RMLVocab.FilePath ) )
			return new FileSourceReference(src, mappingDir);
		else {
			throw new RMLParserException(
				"The following object of an rml:source triple has an unsupported or unspecified type: " + src
			);
		}
	}

	/**
	 * This function implements lines 1-10 of Algorithm 2 of the paper.
	 *
	 * @param tm - a triples map
	 * @param sm - the subject map of tm
	 * @param pm - the predicate map of tm, may be {@code null}
	 * @param om - the object map of tm, may be {@code null}
	 * @return
	 */
	public static Set<String> extractQueries( final Resource tm,
	                                          final Resource sm,
	                                          final Resource pm,
	                                          final Resource om )
			throws RMLParserException
	{
		final Set<String> queries = new HashSet<>();

		// lines 3-4 of Algorithm 2
		extractQueriesOfReferenceValuedExprMap(sm, queries);
		if ( pm != null ) extractQueriesOfReferenceValuedExprMap(pm, queries);
		if ( om != null ) extractQueriesOfReferenceValuedExprMap(om, queries);

		// lines 5-6 of Algorithm 2
		extractQueriesOfTemplateValuedExprMap(sm, queries);
		if ( pm != null ) extractQueriesOfTemplateValuedExprMap(pm, queries);
		if ( om != null ) extractQueriesOfTemplateValuedExprMap(om, queries);

		// lines 7 and 9-10 of Algorithm 2
		if ( om != null ) {
			final StmtIterator itJC = om.listProperties( RMLVocab.joinCondition );
			while ( itJC.hasNext() ) {
				final RDFNode o = itJC.next().getObject();
				if ( ! o.isResource() )
					throw new RMLParserException("There is a triples map (" + tm.toString() + ") with an rml:joinCondition that is not a resource (IRI or bnode).");

				final Resource jc = o.asResource();
				final Resource jccm;
				try {
					// - line 7
					jccm = ModelUtils.getSingleMandatoryResourceProperty( jc, RMLVocab.childMap );
				}
				catch ( final IllegalArgumentException e ) {
					throw new RMLParserException( e.getMessage() );
				}

				// - lines 9-10
				extractQueriesOfReferenceValuedExprMap(jccm, queries);
				extractQueriesOfTemplateValuedExprMap(jccm, queries);
			}
		}

		// lines 8 and 9-10 of Algorithm 2
		final StmtIterator itCTMs = tm.getModel().listStatements(null, RMLVocab.parentTriplesMap, tm);
		while ( itCTMs.hasNext() ) {
			final StmtIterator itJC = itCTMs.next().getSubject().listProperties( RMLVocab.joinCondition );
			while ( itJC.hasNext() ) {
				final RDFNode o = itJC.next().getObject();
				if ( ! o.isResource() )
					throw new RMLParserException("There is a triples map (" + tm.toString() + ") with an rml:joinCondition that is not a resource (IRI or bnode).");

				final Resource jc = o.asResource();
				final Resource jcpm;
				try {
					// - line 8
					jcpm = ModelUtils.getSingleMandatoryResourceProperty( jc, RMLVocab.parentMap );
				}
				catch ( final IllegalArgumentException e ) {
					throw new RMLParserException( e.getMessage() );
				}

				// - lines 9-10
				extractQueriesOfReferenceValuedExprMap(jcpm, queries);
				extractQueriesOfTemplateValuedExprMap(jcpm, queries);
			}
		}

		return queries;
	}

	public static void extractQueriesOfReferenceValuedExprMap( final Resource termMap,
	                                                           final Set<String> queries ) {
		final StmtIterator it = termMap.listProperties( RMLVocab.reference );
		while ( it.hasNext() ) {
			final RDFNode o = it.next().getObject();
			if ( o.isLiteral() ) {
				final String lex = o.asLiteral().getLexicalForm();
				queries.add(lex);
			}
		}
	}

	public static void extractQueriesOfTemplateValuedExprMap( final Resource termMap,
	                                                          final Set<String> queries ) {
		final StmtIterator it = termMap.listProperties( RMLVocab.template );
		while ( it.hasNext() ) {
			final RDFNode o = it.next().getObject();
			if ( o.isLiteral() ) {
				final String lex = o.asLiteral().getLexicalForm();
				extractQueriesFromTemplate(lex, queries);
			}
		}
	}

	public static void extractQueriesFromTemplate( final String t,
	                                               final Set<String> queries ) {
		int fromIdx = 0;
		while ( fromIdx < t.length() ) {
			final int idx1 = t.indexOf('{', fromIdx);
			if ( idx1 == -1 ) return;

			final int idx2 = t.indexOf('}', idx1);
			if ( idx2 == -1 ) return;

			final String extractedQueryString = t.substring(idx1+1, idx2);
			queries.add(extractedQueryString);

			fromIdx = idx2 + 1;
		}
	}

	/**
	 * This function implements lines 11-13 of Algorithm 2 in a generic way;
	 * that is, the resulting map P contains the query string rather than
	 * concrete query objects.
	 *
	 * @param queries
	 * @param attrNamePrefix - to be used for creating the names of the attributes
	 * @return
	 */
	public static Map<String, String> createPwithStrings( final Set<String> queries,
	                                                      final String attrNamePrefix ) {
		final Map<String, String> PwithStrings = new HashMap<>();
		int i = 1;
		for ( final String queryString : queries ) {
			final String a = attrNamePrefix + i; // fresh attribute name
			PwithStrings.put(a, queryString);
			i++;

			//System.out.println( "createPwithStrings: " + a + " -> " + "'" + queryString + "'" );
		}

		return PwithStrings;
	}

	/**
	 * Given a version of map P in which the queries are represented just as
	 * strings, this function creates a version of P in which the queries are
	 * represented as {@link JsonPathQuery} objects.
	 *
	 * @param PwithStrings
	 * @param tm - the triples maps for which the given queries have been
	 *             extracted; this is used only when an exception needs to
	 *             be thrown
	 * @return
	 * @throws RMLParserException
	 */
	public static Map<String, JsonPathQuery> createP( final Map<String, String> PwithStrings,
	                                                  final Resource tm )
			throws RMLParserException
	{
		final Map<String, JsonPathQuery> P = new HashMap<>();
		for ( final Map.Entry<String, String> e : PwithStrings.entrySet() ) {
			final String attr = e.getKey();
			final String qStr = e.getValue();

			final JsonPathQuery q;
			try {
				q = new JsonPathQuery(qStr);
			}
			catch ( final Exception ex ) {
				throw new RMLParserException("There is a triples map (" + tm.toString() + ") for which a query string has been extracted (" + qStr + ") that cannot be parsed into a JSONPath expression.", ex);
			}

			P.put(attr, q);
		}

		return P;
	}

	public static Map<String, String> createReverseP( final Map<String, String> PwithStrings ) {
		final Map<String, String> reverse = new HashMap<>();
		for ( final Map.Entry<String, String> e : PwithStrings.entrySet() ) {
			reverse.put( e.getValue(), e.getKey() );
		}

		return reverse;
	}

	/**
	 * This function implements Algorithm 3 of the paper.
	 *
	 * @param u
	 * @param baseIRI
	 * @param reverseP - maps the extracted query strings to the attributes
	 *                   to which these queries are assigned by P
	 * @return
	 */
	public static ExtendExpression createExtendExpression( final Resource u,
	                                                       final Node baseIRI,
	                                                       final Map<String, String> reverseP )
			throws RMLParserException
	{
		try {
			// line 1 of Algorithm 3
			final RDFNode c = ModelUtils.getSingleOptionalProperty( u, RMLVocab.constant );
			if ( c != null ) {
				return new ExtendExprConstant( c.asNode() );
			}

			// preparation for lines 3-12 of Algorithm 3
			final RDFNode r = ModelUtils.getSingleOptionalProperty( u, RMLVocab.reference );
			final RDFNode t = ModelUtils.getSingleOptionalProperty( u, RMLVocab.template );
			final ExtendExpression extExpr;

			// lines 3-12 of Algorithm 3
			if ( r != null && t == null ) {
				// lines 3-4 of Algorithm 3
				if ( ! r.isLiteral() )
					throw new RMLParserException( "The object (" + u.toString() + ") of an rml:reference statement is not a literal.");

				final String lex = r.asLiteral().getLexicalForm();
				final String attr = reverseP.get(lex);
				if ( attr == null )
					throw new IllegalArgumentException("No attribute for the query: '" + lex + "'"); // this shouldn't happen

				extExpr = new ExtendExprAttribute(attr);
			}
			else if ( t != null && r == null ) {
				// lines 5-12 of Algorithm 3
				if ( ! t.isLiteral() )
					throw new RMLParserException( "The object (" + u.toString() + ") of an rml:template statement is not a literal.");

				final String lex = t.asLiteral().getLexicalForm();

				final List<ExtendExpression> subExpressions = split(lex, reverseP);
				if ( subExpressions.isEmpty() ) {
					final Node n = NodeFactory.createLiteralString("");
					extExpr = new ExtendExprConstant(n);
				}
				else if ( subExpressions.size() == 1 ) {
					extExpr = subExpressions.get(0);
				}
				else {
					extExpr = new ExtendExprFunction( ExtnFct_Concat.instance,
					                                  subExpressions );
				}
			}
			else if ( t == null && r == null ) {
				// Not explicitly part of Algorithm 3, but needed to cover
				// the case of a term maps with rml:termType rml:BlankNode
				// (which is not covered by the algorithm!).
				extExpr = null;
			}
			else {
				throw new RMLParserException( "One of the term maps (" + u.toString() + ") has both an rml:reference and an rml:template statement.");
			}

			// line 13 of Algorithm 3
			final RDFNode type = ModelUtils.getSingleOptionalProperty( u, RMLVocab.termType );
			if ( type != null && RMLVocab.BlankNode.equals(type) ) {
				if ( extExpr == null ) {
					// This case is not covered by Algorithm 3,
					// which is a bug in the algorithm.
					return new ExtendExprFunction( ExtnFct_NewBNode.instance );
				}
				else {
					return new ExtendExprFunction( ExtnFct_ToBNode.instance,
					                               extExpr );
				}
			}

			if ( extExpr == null ) {
				throw new RMLParserException( "One of the term maps (" + u.toString() + ") does not have an rml:reference or rml:template statement.");
			}

			// line 14 of Algorithm 3
			final RDFNode dt = ModelUtils.getSingleOptionalProperty( u, RMLVocab.datatype );
			if ( dt != null && dt.isURIResource() ) {
				final Node dtNode = dt.asNode();
				return new ExtendExprFunction( ExtnFct_ToLiteral.instance,
				                               extExpr,
				                               new ExtendExprConstant(dtNode) );
			}

			// line 15 of Algorithm 3
			if ( type != null && RMLVocab.Literal.equals(type) ) {
				final Node dtNode = XSD.xstring.asNode();
				return new ExtendExprFunction( ExtnFct_ToLiteral.instance,
				                               extExpr,
				                               new ExtendExprConstant(dtNode) );
			}

			// line 16 of Algorithm 3 (the first check, type==null, is not
			// in Algorithm 3 in the paper, which is a bug in that algorithm)
			if ( type == null && r != null && r.isLiteral() ) {
				final StmtIterator it = u.getModel().listStatements( null,
				                                                     RMLVocab.objectMap,
				                                                     u );
				if ( it.hasNext() ) {
					final Node dtNode = XSD.xstring.asNode();
					return new ExtendExprFunction( ExtnFct_ToLiteral.instance,
					                               extExpr,
					                               new ExtendExprConstant(dtNode) );
				}
			}

			// line 17 of Algorithm 3
			return new ExtendExprFunction( ExtnFct_ToIRI.instance,
			                               extExpr,
			                               new ExtendExprConstant(baseIRI) );
		}
		catch ( final IllegalArgumentException e ) {
			throw new RMLParserException( e.getMessage(), e );
		}
	}

	public static List<ExtendExpression> split( final String t,
	                                            final Map<String, String> reverseP )
			throws RMLParserException
	{
		final List<ExtendExpression> subExpressions = new ArrayList<>();

		int curIdx = 0;
		while ( curIdx < t.length() ) {
			final int idx1 = t.indexOf('{', curIdx);

			final int idxAfterCurrentNormalSubString;
			final int idx2;
			if ( idx1 == -1 ) {
				idxAfterCurrentNormalSubString = t.length();
				idx2 = -1;
			}
			else {
				idxAfterCurrentNormalSubString = idx1;
				idx2 = t.indexOf('}', idx1);
			}

			if ( curIdx < idxAfterCurrentNormalSubString ) {
				final String normalSubString = t.substring(curIdx,
				                                           idxAfterCurrentNormalSubString);
				final Node n = NodeFactory.createLiteralString(normalSubString);
				subExpressions.add( new ExtendExprConstant(n) );
			}

			if ( idx2 == -1 && idx1 != -1) {
				throw new RMLParserException( "The following rml:template contains a '{' without a corresponding '}': " + t);
			}
			else if ( idx2 != -1 ) {
				final String querySubString = t.substring(idx1+1, idx2);
				final String attr = reverseP.get(querySubString);
				if ( attr == null )
					throw new IllegalArgumentException("One of the query strings (" +querySubString + ") is not in the reverse-of-P mapping: " + reverseP); // this shouldn't happen

				subExpressions.add( new ExtendExprAttribute(attr) );

				curIdx = idx2 + 1;
			}
			else {
				curIdx = t.length();
			}
		}

		return subExpressions;
	}

	protected static class MySourceReference implements SourceReference {
		public final Node node;
		public MySourceReference( final Node node ) { this.node = node; }
		public MySourceReference( final Resource r ) { this( r.asNode() ); }

		@Override
		public boolean equals( final Object other ) {
			if ( other == this ) return true;

			return (    other instanceof MySourceReference sr
			         && sr.node.equals(node) );
		}
	}

	public static class FileSourceReference implements SourceReference {
		public final File file;
		public FileSourceReference( final File file ) { this.file = file; }
		public FileSourceReference( final Resource r, final File mappingDir ) {
			final Statement s = r.getProperty( RMLVocab.path );
			if ( s == null || ! s.getObject().isLiteral() )
				throw new IllegalArgumentException( "Missing or invalid rml:path on " + r );

			final Statement rootStatement = r.getProperty( RMLVocab.root );
			final String rootPath;

			if ( rootStatement != null ) {
				final RDFNode rootNode = rootStatement.getObject();

				if ( rootNode.isLiteral() ) {
					rootPath = rootNode.asLiteral().getString();
				}
				else if ( rootNode.isURIResource() ) {
					final String uri = rootNode.asResource().getURI();
					if ( uri.equals(RMLVocab.CurrentWorkingDirectory.getURI()) )
						rootPath = System.getProperty( "user.dir" );
					else if ( uri.equals(RMLVocab.MappingDirectory.getURI()) )
						rootPath = mappingDir.toString();
					else
						throw new IllegalArgumentException( "Unknown rml:root resource: " + uri );
				}
				else
					throw new IllegalArgumentException( "Unsupported rml:root value type on " + r + ": " + rootNode );
			}
			else
				rootPath = System.getProperty( "user.dir" );

			this.file = new File( rootPath, s.getString() );
		}

		@Override
		public boolean equals( final Object other ) {
			if ( other == this ) return true;

			return (    other instanceof FileSourceReference sr
			         && sr.file.equals(file) );
		}

		public File getFile() { return file; }
	}
}
