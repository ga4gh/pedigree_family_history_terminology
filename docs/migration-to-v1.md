# Migrating to KIN v1

This page lists every KIN identifier whose label, position or status differs between the pre-v1 ontology (version `2021-08-05`, the `main` branch before v1) and KIN v1. Use it to convert data that cite pre-v1 terms.

Identifiers are written `KIN_nnn` as in the ontology. In data they are usually written as CURIEs, `KIN:nnn`.

**No identifier released before v1 changes meaning in v1.** An identifier that was a biological term in `2021-08-05` is still a biological term, and the same holds for social/legal terms. Earlier drafts of v1 did reuse eight identifiers for social/legal terms. That change was never released and has been undone: see section 5 if you wrote data against a draft.

## 1. Relabelled, same meaning

| Identifier | Label before v1 | Label in v1 |
| --- | --- | --- |
| `KIN_008` | isFullsiblingOf | isFullSiblingOf |
| `KIN_013` | isParentalSiblingOf | isBiologicalParentalSiblingOf |
| `KIN_014` | isCousinOf | isBiologicalCousinOf |
| `KIN_015` | isMaternalCousinOf | isBiologicalMaternalCousinOf |
| `KIN_016` | isPaternalCousinOf | isBiologicalPaternalCousinOf |
| `KIN_017` | isGrandparentOf | isBiologicalGrandparentOf |
| `KIN_018` | isGreatGrandparentOf | isBiologicalGreatGrandparentOf |
| `KIN_036` | isGrandchildOf | isBiologicalGrandchildOf |
| `KIN_047` | isGreatGrandchildOf | isBiologicalGreatGrandchildOf |
| `KIN_052` | isMaternalGrandparentOf | isBiologicalMaternalGrandparentOf |
| `KIN_053` | isPaternalGrandparentOf | isBiologicalPaternalGrandparentOf |

Apart from the spelling fix to `KIN_008`, each of these was under `KIN_002` (isBiologicalRelativeOf) before v1 and still is. The label now says "Biological" because v1 adds a social/legal counterpart for each, under a new identifier (section 4). The old label is kept as a `skos:altLabel`. Data that cite these identifiers need no conversion.

`KIN_036` and `KIN_047` are still the inverses of `KIN_017` and `KIN_018`.

## 2. Deprecated identifiers

Deprecated identifiers stay in the ontology and are never reused. Each is marked `owl:deprecated`, has a label that starts with "obsolete", has no logical axioms, and points with `oboInOwl:consider` to the active term or terms to use in its place.

| Identifier | Label | Replacement | Note |
| --- | --- | --- | --- |
| `KIN_030` | isConsanguineousPartnerOf | `KIN_026` isPartnerOf | Consanguinity is recorded on the Pedigree `Relationship`, not in the term |
| `KIN_031` | hasSex | None | Sex is recorded on the Pedigree `Individual` |
| `KIN_039` | hasGestationalCarrier | `KIN_005` isGestationalCarrierOf | **Direction is reversed:** swap subject and object |
| `KIN_046` | hasParentalSibling | `KIN_215` isBiologicalNiblingOf, or `KIN_216` isSocialLegalNiblingOf | Same direction |
| `KIN_051` | isSeparatedConsanguineousPartnerOf | `KIN_050` isSeparatedPartnerOf | Consanguinity is recorded on the Pedigree `Relationship` |
| `KIN_058` | isMaternalUncleOf | `KIN_202` isBiologicalMaternalParentalSiblingOf | Sex is recorded on the Pedigree `Individual` |
| `KIN_059` | isPaternalUncleOf | `KIN_203` isBiologicalPaternalParentalSiblingOf | As above |
| `KIN_060` | isMaternalAuntOf | `KIN_202` isBiologicalMaternalParentalSiblingOf | As above |
| `KIN_061` | isPaternalAuntOf | `KIN_203` isBiologicalPaternalParentalSiblingOf | As above |
| `KIN_004` | isSpermDonorOf | `KIN_225` isSpermParentOf and `KIN_222` isGameteDonorOf, together | Proposed, under review. The biological fact and the donor role are stated separately |
| `KIN_006` | isSurrogateOvumDonorOf | `KIN_027` isBiologicalMotherOf and `KIN_222` isGameteDonorOf, together | Proposed, under review |
| `KIN_038` | isOvumDonorOf | `KIN_224` isEggParentOf and `KIN_222` isGameteDonorOf, together | Proposed, under review |

## 3. Same identifier, different position or axioms

| Identifier | Label | Change |
| --- | --- | --- |
| `KIN_001` | isRelativeOf | No longer transitive |
| `KIN_003` | isBiologicalParentOf | Defined as having provided the egg or the sperm from which the other person was conceived. `KIN_224` isEggParentOf and `KIN_225` isSpermParentOf are under it; the donor terms `KIN_004` and `KIN_038` no longer are. Earlier drafts of v1 deprecated `KIN_003` and introduced `KIN_200` in its place; `KIN_200` is withdrawn (section 5) |
| `KIN_004` | isSpermDonorOf | Was under `KIN_003` (biological parent); now directly under `KIN_002`. A donor is no longer inferred to be a biological parent. The restriction of the subject to `Man` is removed |
| `KIN_005` | isGestationalCarrierOf | Was directly under `KIN_001`; now under `KIN_002`. Its inverse `KIN_039` is deprecated. The definition now covers any carrier who did not provide the egg, whether or not the pregnancy was carried on behalf of another |
| `KIN_006` | isSurrogateOvumDonorOf | Was under `KIN_005` and `KIN_038`; now directly under `KIN_002` |
| `KIN_008` | isFullSiblingOf | No longer transitive |
| `KIN_009` | isMultipleBirthSiblingOf | Was under `KIN_008` (full sibling); now under `KIN_002`. No longer transitive. Says nothing about genetic parentage |
| `KIN_010` | isMonozygoticMultipleBirthSiblingOf | Now under both `KIN_008` and `KIN_009`. No longer transitive |
| `KIN_011` | isPolyzygoticMultipleBirthSiblingOf | Redefined as "developed from different zygotes". No longer transitive |
| `KIN_015`, `KIN_016` | isBiologicalMaternalCousinOf, isBiologicalPaternalCousinOf | No longer symmetric: A's maternal cousin can be B's paternal cousin |
| `KIN_024` | isSiblingFigureOf | Now symmetric |
| `KIN_027` | isBiologicalMotherOf | Was under `KIN_003`; now under `KIN_224` isEggParentOf. The restriction of the subject to `Woman` is removed |
| `KIN_028` | isBiologicalFatherOf | Was under `KIN_003`; now under `KIN_225` isSpermParentOf. The restriction of the subject to `Man` is removed |
| `KIN_029` | isMitochondrialDonorOf | Was directly under `KIN_001`; now under `KIN_002`. The restriction of the subject to `Woman` is removed |
| `KIN_032` | isBiologicalChildOf | Still the inverse of `KIN_003`; both are now defined on egg or sperm |
| `KIN_038` | isOvumDonorOf | Was under `KIN_003`; now directly under `KIN_002`. The restriction of the subject to `Woman` is removed |
| `KIN_056`, `KIN_057` | Maternal and paternal step sibling terms | Now symmetric. The definitions are reworded to match: two step-siblings linked through one person, who is the mother (`KIN_056`) or father (`KIN_057`) of one and the step-parent of the other. They no longer say "the same woman" or "the same man", and no longer require the child to be a biological child |

The classes `KIN_993` (Woman) and `KIN_994` (Man) are no longer defined through `KIN_031` (hasSex). Every sex-based domain or range restriction is removed; besides the terms above, that affects `KIN_005` and `KIN_006`.

## 4. New identifiers

| Identifier | Label | Branch |
| --- | --- | --- |
| `KIN_202` | isBiologicalMaternalParentalSiblingOf | Biological |
| `KIN_203` | isBiologicalPaternalParentalSiblingOf | Biological |
| `KIN_211` | isBiologicalMaternalGreatGrandparentOf | Biological |
| `KIN_212` | isBiologicalPaternalGreatGrandparentOf | Biological |
| `KIN_213` | isSocialLegalMaternalParentalSiblingOf | Social/legal |
| `KIN_214` | isSocialLegalPaternalParentalSiblingOf | Social/legal |
| `KIN_215` | isBiologicalNiblingOf | Biological |
| `KIN_216` | isSocialLegalNiblingOf | Social/legal |
| `KIN_217` | isSocialLegalGrandchildOf | Social/legal |
| `KIN_218` | isSocialLegalGreatGrandchildOf | Social/legal |
| `KIN_219` | isAdoptedChildOf | Social/legal |
| `KIN_220` | isFosterChildOf | Social/legal |
| `KIN_221` | isStepChildOf | Social/legal |
| `KIN_222` | isGameteDonorOf (proposed, under review) | Social/legal |
| `KIN_223` | isDonorConceivedChildOf (proposed, under review) | Social/legal |
| `KIN_224` | isEggParentOf | Biological |
| `KIN_225` | isSpermParentOf | Biological |
| `KIN_226` | isSocialLegalParentalSiblingOf | Social/legal |
| `KIN_227` | isSocialLegalCousinOf | Social/legal |
| `KIN_228` | isSocialLegalMaternalCousinOf | Social/legal |
| `KIN_229` | isSocialLegalPaternalCousinOf | Social/legal |
| `KIN_230` | isSocialLegalGrandparentOf | Social/legal |
| `KIN_231` | isSocialLegalGreatGrandparentOf | Social/legal |
| `KIN_232` | isSocialLegalMaternalGrandparentOf | Social/legal |
| `KIN_233` | isSocialLegalPaternalGrandparentOf | Social/legal |

## 5. If you used a draft of v1

This section matters only for data written against a draft of KIN v1, that is a version string of `v1` or `2026-12-14`. Data that cite the `2021-08-05` ontology are not affected.

Drafts of v1 moved eight released identifiers to the social/legal branch and gave their biological meaning to new identifiers. Reviewers pointed out that existing data would then change meaning without any visible change. The released identifiers are back to their biological meaning, the draft identifiers are withdrawn, and the social/legal terms have new identifiers. `KIN_003` was restored the same way earlier.

**Withdrawn draft identifiers.** These were never released. They are not in the ontology and will not be used again.

| Withdrawn draft identifier | Label | Use instead |
| --- | --- | --- |
| `KIN_200` | isBiologicalParentOf | `KIN_003` |
| `KIN_201` | isBiologicalParentalSiblingOf | `KIN_013` |
| `KIN_204` | isBiologicalCousinOf | `KIN_014` |
| `KIN_205` | isBiologicalMaternalCousinOf | `KIN_015` |
| `KIN_206` | isBiologicalPaternalCousinOf | `KIN_016` |
| `KIN_207` | isBiologicalGrandparentOf | `KIN_017` |
| `KIN_208` | isBiologicalMaternalGrandparentOf | `KIN_052` |
| `KIN_209` | isBiologicalPaternalGrandparentOf | `KIN_053` |
| `KIN_210` | isBiologicalGreatGrandparentOf | `KIN_018` |

**Identifiers that a draft used for a social/legal term.** In draft data only, replace each identifier in the first column with the one in the last.

| Identifier | Draft label (social/legal) | Use instead |
| --- | --- | --- |
| `KIN_013` | isSocialLegalParentalSiblingOf | `KIN_226` |
| `KIN_014` | isSocialLegalCousinOf | `KIN_227` |
| `KIN_015` | isSocialLegalMaternalCousinOf | `KIN_228` |
| `KIN_016` | isSocialLegalPaternalCousinOf | `KIN_229` |
| `KIN_017` | isSocialLegalGrandparentOf | `KIN_230` |
| `KIN_018` | isSocialLegalGreatGrandparentOf | `KIN_231` |
| `KIN_052` | isSocialLegalMaternalGrandparentOf | `KIN_232` |
| `KIN_053` | isSocialLegalPaternalGrandparentOf | `KIN_233` |

Convert the second table before the first, or in one pass, so that a converted identifier is not converted twice.
