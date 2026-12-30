# Changelog
All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/), and
this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [unreleased]

### Added
- Support for joins in the RML processor ([#785](https://github.com/LiUSemWeb/HeFQUIN/pull/785), [#810](https://github.com/LiUSemWeb/HeFQUIN/pull/810), [#816](https://github.com/LiUSemWeb/HeFQUIN/pull/816)).
- Example RML mapping and corresponding JSON source file added to the examples directory ([#810](https://github.com/LiUSemWeb/HeFQUIN/pull/810)).
- New physical plan rewriting rule that removes unnecessary deduplication operators ([#779](https://github.com/LiUSemWeb/HeFQUIN/pull/779)).
### Changed
- SPARQL endpoints do not anymore need to be specified in the federation description ([#809](https://github.com/LiUSemWeb/HeFQUIN/pull/809)).
- Reorganization of the parallel implementation of bind join, reducing the number of bind-join requests in some cases ([#819](https://github.com/LiUSemWeb/HeFQUIN/pull/819)).
- Use a hash join for the local post-processing in the sequential implementation of bind join ([#813](https://github.com/LiUSemWeb/HeFQUIN/pull/813)).
- Extend hash indexes for solution mappings with option for enforcing set semantics ([#812](https://github.com/LiUSemWeb/HeFQUIN/pull/812)).
- Avoid creating unnecessary Java objects in the hash indexes for solution mappings ([#817](https://github.com/LiUSemWeb/HeFQUIN/pull/817)).
- Minor extension of the printing functionality for (RML-based) mapping expressions ([#810](https://github.com/LiUSemWeb/HeFQUIN/pull/810)).
### Planned for Next Release
- SHACL shapes for the federation description vocabulary ([#537](https://github.com/LiUSemWeb/HeFQUIN/issues/537)).


## [0.0.15] - 2026-12-06

### Added
- Support for ORDER BY directly within the HeFQUIN engine ([#765](https://github.com/LiUSemWeb/HeFQUIN/pull/765), [#775](https://github.com/LiUSemWeb/HeFQUIN/pull/775), [#790](https://github.com/LiUSemWeb/HeFQUIN/pull/790), [#794](https://github.com/LiUSemWeb/HeFQUIN/pull/794)).
- New logical plan rewriting rule that redistributes filters across the subplans under joins ([#763](https://github.com/LiUSemWeb/HeFQUIN/pull/763), [#780](https://github.com/LiUSemWeb/HeFQUIN/pull/780)).
- New logical plan rewriting rule that removes redundant filters ([#781](https://github.com/LiUSemWeb/HeFQUIN/pull/781)).
- New physical plan rewriting rule that merges stacked project operators ([#792](https://github.com/LiUSemWeb/HeFQUIN/pull/792)).
- Extend the CLI program for RML processing with options to print the mapping expression that is used ([#797](https://github.com/LiUSemWeb/HeFQUIN/pull/797)).
- New physical operator for ORDER BY in combination with LIMIT ([#783](https://github.com/LiUSemWeb/HeFQUIN/pull/783), [#788](https://github.com/LiUSemWeb/HeFQUIN/pull/788)). <-- not complete yet
- Support for joins in the RML processor ([#785](https://github.com/LiUSemWeb/HeFQUIN/pull/785)). <-- not complete yet
### Changed
- Prevent performance degradation when many threads access the MapDB cache concurrently ([#786](https://github.com/LiUSemWeb/HeFQUIN/pull/786)).
- Bug fix: remove Jena-renamed variables, which prevents "Bad Request" responses ([#798](https://github.com/LiUSemWeb/HeFQUIN/pull/798), [#804](https://github.com/LiUSemWeb/HeFQUIN/pull/804)).
- Bug fix: handle queries that have VALUES-SERVICE combinations within UNION branches, OPTIONAL branches, and subqueries ([#799](https://github.com/LiUSemWeb/HeFQUIN/pull/799), [#801](https://github.com/LiUSemWeb/HeFQUIN/pull/801), [#803](https://github.com/LiUSemWeb/HeFQUIN/pull/803), [9d8057d](https://github.com/LiUSemWeb/HeFQUIN/commit/9d8057d2f00596b260b95f735733d0265fef273e)).
- Bug fix: projection was lost when converting a (logical) multi-join into a sequence of (physical) bind joins ([#792](https://github.com/LiUSemWeb/HeFQUIN/pull/792)).
- Avoid printing unnecessary exceptions in CLI ([#795](https://github.com/LiUSemWeb/HeFQUIN/pull/795)).
- Increased defaultParallelRequestLimitPerServer in the config file ([#805](https://github.com/LiUSemWeb/HeFQUIN/pull/805)).


## [0.0.14] - 2026-10-22

### Added
- Support for ORDER BY directly within the HeFQUIN engine ([#765](https://github.com/LiUSemWeb/HeFQUIN/pull/765)). <-- not complete yet
- Add framework for rewriting rules for physical plans ([#768](https://github.com/LiUSemWeb/HeFQUIN/pull/768)). <-- not in use yet
### Changed
- Increase the size of the thread pools from 10 to 1000 ([#758](https://github.com/LiUSemWeb/HeFQUIN/pull/758)).
- Use a union of bind joins as physical plan for a join with an multi-request operator ([#759](https://github.com/LiUSemWeb/HeFQUIN/pull/759). [#762](https://github.com/LiUSemWeb/HeFQUIN/pull/762)).
- Bug fix in handling the CLI option to bypass the cache for data retrieval requests ([#770](https://github.com/LiUSemWeb/HeFQUIN/pull/770)).
- Bug fix: in-memory cache used same cache keys for data retrieval responses and cardinality responses ([#772](https://github.com/LiUSemWeb/HeFQUIN/pull/772)).
- Bug fix: prevent MapDB cache corruption due to unfinished updates ([#773](https://github.com/LiUSemWeb/HeFQUIN/pull/773))


## [0.0.13] - 2026-10-07

### Added
- Support for authentication ([#664](https://github.com/LiUSemWeb/HeFQUIN/pull/664), [#676](https://github.com/LiUSemWeb/HeFQUIN/pull/676), [#680](https://github.com/LiUSemWeb/HeFQUIN/pull/680), [#701](https://github.com/LiUSemWeb/HeFQUIN/pull/701), [#704](https://github.com/LiUSemWeb/HeFQUIN/pull/704), [#705](https://github.com/LiUSemWeb/HeFQUIN/pull/705), [#723](https://github.com/LiUSemWeb/HeFQUIN/pull/723), [#735](https://github.com/LiUSemWeb/HeFQUIN/pull/735)).
- New query plan operator that covers multiple requests with the same pattern to different federation members ([#677](https://github.com/LiUSemWeb/HeFQUIN/pull/677), [#690](https://github.com/LiUSemWeb/HeFQUIN/pull/690)).
- Extend support for caching to all types of federation members, including REST, GraphQL, and Neo4j ([#590](https://github.com/LiUSemWeb/HeFQUIN/pull/590)).
- CLI options to bypass cache for data retrieval requests and cardinality requests independently during query execution ([#685](https://github.com/LiUSemWeb/HeFQUIN/pull/685), [#715](https://github.com/LiUSemWeb/HeFQUIN/pull/715), [#716](https://github.com/LiUSemWeb/HeFQUIN/pull/716)).
- New logical plan rewriting rule that removes unnecessary project operators ([#693](https://github.com/LiUSemWeb/HeFQUIN/pull/693)).
- Integration test that runs all queries from the examples directory ([#687](https://github.com/LiUSemWeb/HeFQUIN/pull/687)).
- Add option to specify a request limit per federation member ([#703](https://github.com/LiUSemWeb/HeFQUIN/pull/703), [#707](https://github.com/LiUSemWeb/HeFQUIN/pull/707)).
### Changed
- More user-friendly printing of exceptions in the CLI program, including support of the --debug argument for printing the full stack traces ([#699](https://github.com/LiUSemWeb/HeFQUIN/pull/699), [#708](https://github.com/LiUSemWeb/HeFQUIN/pull/708), [#741](https://github.com/LiUSemWeb/HeFQUIN/pull/741)).
- Better handling and recording of exceptions in data retrieval responses ([#706](https://github.com/LiUSemWeb/HeFQUIN/pull/706), [#711](https://github.com/LiUSemWeb/HeFQUIN/pull/711)).
- Minor improvement in MergeRequests: do not merge if it leads to a cross product ([#744](https://github.com/LiUSemWeb/HeFQUIN/pull/744))
- Bug fix: prevent MapDB cache corruption on abrupt termination ([#750](https://github.com/LiUSemWeb/HeFQUIN/pull/750))
- Bug fix: the hefquin-rmlmat program did not actually support the --formatted and the --compress argument ([#675](https://github.com/LiUSemWeb/HeFQUIN/pull/675)).
- Bug fix: adding hashCode() function to the Pair class to avoid unnecessary cache misses in FederationManagerWithCache ([#679](https://github.com/LiUSemWeb/HeFQUIN/pull/679)).
- Bug fix: several relevant Jena operators were not covered by OpUtils ([#734](https://github.com/LiUSemWeb/HeFQUIN/pull/734), [#743](https://github.com/LiUSemWeb/HeFQUIN/pull/743)).
- Merge the various constructors of AsyncFederationAccessManagerImpl into one ([#697](https://github.com/LiUSemWeb/HeFQUIN/pull/697), [#700](https://github.com/LiUSemWeb/HeFQUIN/pull/700)).
- Use HashSet instead of a List for the intermediate result queues between executable operators for queries with DISTINCT ([#746](https://github.com/LiUSemWeb/HeFQUIN/pull/746)).
- Use HashSet instead of a List for data structures in the symmetric hash join and the bind join implementations for queries with DISTINCT ([#747](https://github.com/LiUSemWeb/HeFQUIN/pull/747)).
- Switch dependency direction between hefquin-access and hefquin-pgconnector ([#702](https://github.com/LiUSemWeb/HeFQUIN/pull/702)).
- Move LogicalPlanUtils to a different package ([#745](https://github.com/LiUSemWeb/HeFQUIN/pull/745)).


## [0.0.12] - 2026-08-17

### Added
- Support for *two* persistent cache implementations for federation requests (including cardinality requests): a MapDB-based one and a ChronicleMap-based one, both with support for cache replacement and invalidation policies ([#546](https://github.com/LiUSemWeb/HeFQUIN/pull/546), [#648](https://github.com/LiUSemWeb/HeFQUIN/pull/648), [#658](https://github.com/LiUSemWeb/HeFQUIN/pull/658), [#666](https://github.com/LiUSemWeb/HeFQUIN/pull/666)).
- New CLI program to issue queries to the HeFQUIN service ([#616](https://github.com/LiUSemWeb/HeFQUIN/pull/616), [#643](https://github.com/LiUSemWeb/HeFQUIN/pull/643), [#646](https://github.com/LiUSemWeb/HeFQUIN/pull/646), [#647](https://github.com/LiUSemWeb/HeFQUIN/pull/647), [#653](https://github.com/LiUSemWeb/HeFQUIN/pull/653), [#655](https://github.com/LiUSemWeb/HeFQUIN/pull/655), [#671](https://github.com/LiUSemWeb/HeFQUIN/pull/671)).
- New CLI program to use the RML component of HeFQUIN explicitly ([#601](https://github.com/LiUSemWeb/HeFQUIN/pull/601), [#644](https://github.com/LiUSemWeb/HeFQUIN/pull/644), [#670](https://github.com/LiUSemWeb/HeFQUIN/pull/670)).
- Option to print the query result to a file when using the HeFQUIN CLI ([#671](https://github.com/LiUSemWeb/HeFQUIN/pull/671)).
- Configurable logging when using the HeFQUIN CLI ([#659](https://github.com/LiUSemWeb/HeFQUIN/pull/659)).
### Changed
- Refactoring issueCardinalityRequest to make it generic ([#630](https://github.com/LiUSemWeb/HeFQUIN/pull/630)).
- Refactoring maxParallelRequests handling to eliminate redundant constructors in federation access managers ([#650](https://github.com/LiUSemWeb/HeFQUIN/pull/650)).
- Pushing projection variables and distinct into requests to SPARQL endpoints ([#600](https://github.com/LiUSemWeb/HeFQUIN/issues/600), [#629](https://github.com/LiUSemWeb/HeFQUIN/pull/629), [#638](https://github.com/LiUSemWeb/HeFQUIN/pull/638), [#639](https://github.com/LiUSemWeb/HeFQUIN/pull/639), [#642](https://github.com/LiUSemWeb/HeFQUIN/pull/642)).
- Extending filter push down to l2g and g2l operators ([#667](https://github.com/LiUSemWeb/HeFQUIN/pull/667)).
- Extending the application of vocabulary mappings to (some kinds of) FILTER / BIND expressions ([#660](https://github.com/LiUSemWeb/HeFQUIN/pull/660)).
- Logging for query planner ([#636](https://github.com/LiUSemWeb/HeFQUIN/pull/636), [#637](https://github.com/LiUSemWeb/HeFQUIN/pull/637)).
- Refactoring of  the context objects that are passed around during query processing ([#645](https://github.com/LiUSemWeb/HeFQUIN/pull/645)).
- Hash index for full-retrieval mode of the bind join variants ([#668](https://github.com/LiUSemWeb/HeFQUIN/pull/668)).
- Fixing example vocabulary mapping for Wikidata to make the example query work ([#640](https://github.com/LiUSemWeb/HeFQUIN/pull/640)).
- Removes ChronicleMap-based cardinality-specific cache implementation (ChronicleMapCardinalityCache) and related files ([546](https://github.com/LiUSemWeb/HeFQUIN/pull/546)).
- Remove wrapped response from CardinalityResponseImpl ([#628](https://github.com/LiUSemWeb/HeFQUIN/pull/628)).
- Bug fix in quality assignment during join cardinality estimation ([#665](https://github.com/LiUSemWeb/HeFQUIN/pull/665)).


## [0.0.11] - 2026-05-19

### Added
- Adding a limit on the number of parallel requests that are executed against any particular endpoint/server at any point in time ([#556](https://github.com/LiUSemWeb/HeFQUIN/pull/556)).
- Support for MINUS directly within the HeFQUIN engine ([#586](https://github.com/LiUSemWeb/HeFQUIN/pull/586), [#587](https://github.com/LiUSemWeb/HeFQUIN/pull/587), [#592](https://github.com/LiUSemWeb/HeFQUIN/pull/592)).
- Support for DISTINCT directly within the HeFQUIN engine ([#547](https://github.com/LiUSemWeb/HeFQUIN/pull/547), [#550](https://github.com/LiUSemWeb/HeFQUIN/pull/550), [#555](https://github.com/LiUSemWeb/HeFQUIN/pull/555), [#558](https://github.com/LiUSemWeb/HeFQUIN/pull/558)).
- Support for projection directly within the HeFQUIN engine ([#566](https://github.com/LiUSemWeb/HeFQUIN/pull/566), [#568](https://github.com/LiUSemWeb/HeFQUIN/pull/568), [#574](https://github.com/LiUSemWeb/HeFQUIN/pull/574)).
- Adding a new hash join algorithm and a (logical) left join operator; removing the right join operator ([#561](https://github.com/LiUSemWeb/HeFQUIN/pull/561)).
- Adding a logical plan rewriting that removes subplans that are guaranteed to produce the empty result ([#584](https://github.com/LiUSemWeb/HeFQUIN/pull/584), [#593](https://github.com/LiUSemWeb/HeFQUIN/pull/593)).
- Adding a logical plan rewriting that pushes project operators ([#580](https://github.com/LiUSemWeb/HeFQUIN/pull/580)).
- Initial version of a CLI tool to use the RML component of HeFQUIN explicitly ([#601](https://github.com/LiUSemWeb/HeFQUIN/pull/601)).
### Changed
- Reorganization of the vocabulary for federation descriptions ([#597](https://github.com/LiUSemWeb/HeFQUIN/pull/597), [#615](https://github.com/LiUSemWeb/HeFQUIN/pull/615)).
- Makes the parallel version of VALUES-based bind join the default bind-join variant ([#623](https://github.com/LiUSemWeb/HeFQUIN/pull/623)).
- Refactoring the code of the logical plan rewriting rules to use the visitor pattern ([#560](https://github.com/LiUSemWeb/HeFQUIN/pull/560), [#569](https://github.com/LiUSemWeb/HeFQUIN/pull/569), [#571](https://github.com/LiUSemWeb/HeFQUIN/pull/571), [#575](https://github.com/LiUSemWeb/HeFQUIN/pull/575)).
- More effective filter push down and cardinality estimation for the case of a filter over a fixed-solmap operator ([#588](https://github.com/LiUSemWeb/HeFQUIN/pull/588)).
- Extending filter push down with the option to push also into the pattern of a gpAdd operator ([#589](https://github.com/LiUSemWeb/HeFQUIN/pull/589)).
- Bug fix in the executable operator for BIND ([#612](https://github.com/LiUSemWeb/HeFQUIN/pull/612)).
- Separation of logical and physical plans for mapping algebra ([#581](https://github.com/LiUSemWeb/HeFQUIN/pull/581), [#596](https://github.com/LiUSemWeb/HeFQUIN/pull/596)).
- Fix in RML-to-algebra translation algorithm ([#610](https://github.com/LiUSemWeb/HeFQUIN/pull/610)).
- Fix in code that expands URI templates ([#611](https://github.com/LiUSemWeb/HeFQUIN/pull/611)).
- Removes unused provenance-related methods from DataRetrievalResponse ([#582](https://github.com/LiUSemWeb/HeFQUIN/pull/582)).
- Removes deprecated federation access manager ([#626](https://github.com/LiUSemWeb/HeFQUIN/pull/627)).
- Changes some of the example queries to use the QLever SPARQL endpoints for DBpedia and Wikidata ([#620](https://github.com/LiUSemWeb/HeFQUIN/pull/620), [#621](https://github.com/LiUSemWeb/HeFQUIN/pull/621), [#622](https://github.com/LiUSemWeb/HeFQUIN/pull/622)).
- Logging for executable operators ([#608](https://github.com/LiUSemWeb/HeFQUIN/pull/608), [#609](https://github.com/LiUSemWeb/HeFQUIN/pull/609), [#614](https://github.com/LiUSemWeb/HeFQUIN/pull/614), [#617](https://github.com/LiUSemWeb/HeFQUIN/pull/617), [#618](https://github.com/LiUSemWeb/HeFQUIN/pull/618), [#619](https://github.com/LiUSemWeb/HeFQUIN/pull/619), [#624](https://github.com/LiUSemWeb/HeFQUIN/pull/624), [#625](https://github.com/LiUSemWeb/HeFQUIN/pull/625)).


## [0.0.10] - 2026-03-25

### Added
- Support for the UNFOLD operator for CDT literals ([#539](https://github.com/LiUSemWeb/HeFQUIN/pull/539)).
- Support for multiple --fd arguments for the CLI tools, to split the federation description into multiple files ([#529](https://github.com/LiUSemWeb/HeFQUIN/pull/529), [#534](https://github.com/LiUSemWeb/HeFQUIN/pull/534), [#538](https://github.com/LiUSemWeb/HeFQUIN/pull/538)).
- New arguments for the CLI tool to specify files into which the query plans and the statistics should be printed ([#531](https://github.com/LiUSemWeb/HeFQUIN/pull/531), [#536](https://github.com/LiUSemWeb/HeFQUIN/pull/536)).
### Changed
- Bug fix: cache-related statistics for TPF have not been recorded correctly by the federation access manager ([#548](https://github.com/LiUSemWeb/HeFQUIN/pull/548)).


## [0.0.9] - 2026-03-07

### Added
- Support for optional parameters in the template IRIs for REST APIs ([#493](https://github.com/LiUSemWeb/HeFQUIN/pull/493)).
- Support for creating CDT literals in the RML processing component ([#513](https://github.com/LiUSemWeb/HeFQUIN/pull/513)).
- Adding an implementation of the batch-based bind-join algorithm for SPARQL endpoints that issues the bind-join requests without blocking, handling the processing of their responses in parallel ([#499](https://github.com/LiUSemWeb/HeFQUIN/pull/499)).
- Adding a dedicated folder with a few relevant example queries ([#514](https://github.com/LiUSemWeb/HeFQUIN/pull/514), [#517](https://github.com/LiUSemWeb/HeFQUIN/pull/517)).
### Changed
- Change to Hydra vocabulary for the template IRIs of REST APIs in federation descriptions ([#493](https://github.com/LiUSemWeb/HeFQUIN/pull/493)).
- Updated request processors to use an HTTP client provider and shared connection pools ([#495](https://github.com/LiUSemWeb/HeFQUIN/pull/495)).
- Adding unique IDs for plans and sub-plan, and using these in the plan printers ([#500](https://github.com/LiUSemWeb/HeFQUIN/pull/500)).
- Some clean up in the classes for plans and for operators ([#500](https://github.com/LiUSemWeb/HeFQUIN/pull/500)).
- More effective implementation of executable operators that assume that at least a minimum number of input solution mappings are available to process ([#502](https://github.com/LiUSemWeb/HeFQUIN/pull/502)).
- Fixes and improvements related to Web API querying and the related RML functionality ([#502](https://github.com/LiUSemWeb/HeFQUIN/pull/502), [#513](https://github.com/LiUSemWeb/HeFQUIN/pull/513), [#518](https://github.com/LiUSemWeb/HeFQUIN/pull/518), [#519](https://github.com/LiUSemWeb/HeFQUIN/pull/519), [#520](https://github.com/LiUSemWeb/HeFQUIN/pull/520), [#522](https://github.com/LiUSemWeb/HeFQUIN/pull/522)).
- Fixes of inconsistencies and minor mistakes in the vocabulary for federation descriptions ([#523](https://github.com/LiUSemWeb/HeFQUIN/pull/523)).
- Bug fix in the base implementation of the bind-join algorithm, which did not correctly implement bag semantics ([#498](https://github.com/LiUSemWeb/HeFQUIN/pull/498)).
- Bug fix in cardinality-based join reordering ([#501](https://github.com/LiUSemWeb/HeFQUIN/pull/501)).
- Bug fix in join cardinality estimation ([#501](https://github.com/LiUSemWeb/HeFQUIN/pull/501)).


## [0.0.8] - 2026-01-14

### Added
- Initial support for RML-wrapped REST endpoints as federation members ([#486](https://github.com/LiUSemWeb/HeFQUIN/pull/486)).
- Adding a 'numberOfSolMapsRetrievedPerReqOp' entry to the stats of bind joins ([#489](https://github.com/LiUSemWeb/HeFQUIN/pull/489)).
### Changed
- Reimplementation of the printers for logical and for physical plans ([#487](https://github.com/LiUSemWeb/HeFQUIN/pull/487)).
- Bux fix: 'equals' comparison of logical and also of physical plans must take the ID of the root operator into account ([#488](https://github.com/LiUSemWeb/HeFQUIN/pull/488)).


## [0.0.7] - 2025-11-03

### Added
- Basis for proper management of query-planning-related information ([#455](https://github.com/LiUSemWeb/HeFQUIN/pull/455), [#456](https://github.com/LiUSemWeb/HeFQUIN/pull/456), [#461](https://github.com/LiUSemWeb/HeFQUIN/pull/461)).
- Extending the text-based plan printers to include information about expected variables at each level of the plan ([#457](https://github.com/LiUSemWeb/HeFQUIN/pull/457)).
- Adding the bound join algorithm from the FedX paper ([#458](https://github.com/LiUSemWeb/HeFQUIN/pull/458)).
- Adding basic printing of executable plans ([#473](https://github.com/LiUSemWeb/HeFQUIN/pull/473)).
- Adding the option to specify in the config file which logical-to-physical plan converter and which logical-to-physical operator converter should be used, including which physical operators they should consider ([#481](https://github.com/LiUSemWeb/HeFQUIN/pull/481)).
### Changed
- Merging the logical operators tpAdd, bgpAdd, and gpAdd into just one: gpAdd; likewise for tpOptAdd, bgpOptAdd, and gpOptAdd ([#454](https://github.com/LiUSemWeb/HeFQUIN/pull/454)).
- Removing the old StatsPrinter in favor of the new JSON-based one ([#460](https://github.com/LiUSemWeb/HeFQUIN/pull/460)).
- Changing the cardinality-based join ordering heuristic to avoid cardinality requests for plans without joins ([#465](https://github.com/LiUSemWeb/HeFQUIN/pull/465)).
- Removing the "GreedyBasedReordering" heuristic from the default sequence of heuristics of the logical optimizer ([#467](https://github.com/LiUSemWeb/HeFQUIN/pull/467)).
- Upgrading the code base to version 5.5.0 of Jena ([#478](https://github.com/LiUSemWeb/HeFQUIN/pull/478)).
- Reorganizes completely how the federation access manager works ([#480](https://github.com/LiUSemWeb/HeFQUIN/pull/480)).


## [0.0.6] - 2025-06-30

### Added
- Support for multiple VALUES clauses ([#417](https://github.com/LiUSemWeb/HeFQUIN/pull/417)).
- Additional endpoint of the HeFQUIN service to request query processing details ([#406](https://github.com/LiUSemWeb/HeFQUIN/pull/406)).
- Initial GUI with query editor ([#427](https://github.com/LiUSemWeb/HeFQUIN/pull/427)).
- HeFQUINEngineBuilder added as a means to consolidate and simplify the creation of a HeFQUINEngine instance ([#440](https://github.com/LiUSemWeb/HeFQUIN/pull/440), [#441](https://github.com/LiUSemWeb/HeFQUIN/pull/441), and [#448](https://github.com/LiUSemWeb/HeFQUIN/pull/448)).
- ExternalIntegrationDemo added as a means to demonstrate how the HeFQUIN engine can be used directly within the Java code of other Java projects ([#448](https://github.com/LiUSemWeb/HeFQUIN/pull/448)).
### Changed
- Improving the text-based plan printers to make the printed plans easier to look at ([d83c8c2](https://github.com/LiUSemWeb/HeFQUIN/commit/d83c8c227dae2805af8835cf10f412008604c463), [21020c5](https://github.com/LiUSemWeb/HeFQUIN/commit/21020c58f57e26f084ced610917d6ec716f33ac2), [80189b7](https://github.com/LiUSemWeb/HeFQUIN/commit/80189b757b1ee59d3e0c3d647b55ac0a126f5d52), [66d8124](https://github.com/LiUSemWeb/HeFQUIN/commit/66d81248c963d3b790aca57998218b6b77c4625a), [#442](https://github.com/LiUSemWeb/HeFQUIN/pull/442))
- The MergeRequests heuristic does not anymore push BIND operators into requests ([#433](https://github.com/LiUSemWeb/HeFQUIN/pull/433)).
- Fixing and streamlining the various bind join implementations ([#443](https://github.com/LiUSemWeb/HeFQUIN/pull/443) and [e7ae6a9](https://github.com/LiUSemWeb/HeFQUIN/commit/e7ae6a94b68f0553e89a2cedefaf28c7338619c8)).
- Removing the explicit notion of default components from the vocabulary for describing a HeFQUINEngine configuration ([#441](https://github.com/LiUSemWeb/HeFQUIN/pull/441)).
- Replacing the implicit definition of the vocabulary for describing federations by an explicit one ([#432](https://github.com/LiUSemWeb/HeFQUIN/pull/432)).
- Refactoring of DataRetrievalResponse ([#409](https://github.com/LiUSemWeb/HeFQUIN/pull/409)).
- Refactoring of QueryPatternUtils ([#428](https://github.com/LiUSemWeb/HeFQUIN/pull/428)).
- Moving the code for federation access into a separate Maven module called hefquin-access ([#450](https://github.com/LiUSemWeb/HeFQUIN/pull/450)).
- Moving the code generated from the vocabularies into hefquin-vocabs, making that an actual Maven module ([#450](https://github.com/LiUSemWeb/HeFQUIN/pull/450)).

## [0.0.5] - 2025-03-04

Starting the change log at this version.
