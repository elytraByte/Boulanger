package net.boulangermod.boulanger.content.additive;

import net.boulangermod.boulanger.component.value.BakeryAdditiveComponent;
import net.boulangermod.boulanger.content.ingredient.IngredientCategory;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public enum BakeryAdditiveType {
    ASCORBIC_ACID             ("ascorbic_acid",             454000L, IngredientCategory.ADDITIVE),
    CALCIUM_PROPIONATE        ("calcium_propionate",        454000L, IngredientCategory.ADDITIVE),
    SODIUM_PROPIONATE         ("sodium_propionate",         454000L, IngredientCategory.ADDITIVE),
    DIASTATIC_MALT_POWDER     ("diastatic_malt_powder",     454000L, IngredientCategory.ADDITIVE),
    NONDIASTATIC_MALT_POWDER  ("nondiastatic_malt_powder",  454000L, IngredientCategory.ADDITIVE),
    L_CYSTEINE                ("l_cysteine",                113000L, IngredientCategory.ADDITIVE),
    S_500_RED                 ("s_500_red",                 22680000L, IngredientCategory.ADDITIVE),
    IM_PROVE_200              ("im_prove_200",              20412000L, IngredientCategory.ADDITIVE),
    ADVANTAGE_500_CL          ("advantage_500_cl",          10000000L, IngredientCategory.ADDITIVE),
    DATEM                     ("datem",                     454000L, IngredientCategory.ADDITIVE),
    SODIUM_STEAROYL_LACTYLATE ("sodium_stearoyl_lactylate", 454000L, IngredientCategory.ADDITIVE),
    CALCIUM_STEAROYL_LACTYLATE("calcium_stearoyl_lactylate",454000L, IngredientCategory.ADDITIVE),
    SOY_LECITHIN              ("soy_lecithin",             454000L, IngredientCategory.ADDITIVE),
    SUNFLOWER_LECITHIN        ("sunflower_lecithin",       454000L, IngredientCategory.ADDITIVE),
    AZODICARBONAMIDE          ("azodicarbonamide",         454000L, IngredientCategory.ADDITIVE),
    POTASSIUM_BROMATE         ("potassium_bromate",        454000L, IngredientCategory.ADDITIVE),
    CALCIUM_PEROXIDE          ("calcium_peroxide",         454000L, IngredientCategory.ADDITIVE),
    SODIUM_METABISULFITE      ("sodium_metabisulfite",     454000L, IngredientCategory.ADDITIVE),
    SODIUM_BISULFITE          ("sodium_bisulfite",         454000L, IngredientCategory.ADDITIVE),
    MONO_DIGLYCERIDES         ("mono_diglycerides",        454000L, IngredientCategory.ADDITIVE),
    POLYSORBATE_60            ("polysorbate_60",           454000L, IngredientCategory.ADDITIVE),
    POTASSIUM_SORBATE         ("potassium_sorbate",        454000L, IngredientCategory.ADDITIVE),
    SODIUM_BICARBONATE        ("sodium_bicarbonate",       454000L, IngredientCategory.ADDITIVE),
    BAKING_POWDER             ("baking_powder",            454000L, IngredientCategory.ADDITIVE),
    DOUBLE_ACTING_BAKING_POWDER("double_acting_baking_powder",454000L, IngredientCategory.ADDITIVE),
    CREAM_OF_TARTAR           ("cream_of_tartar",          454000L, IngredientCategory.ADDITIVE),
    AMMONIUM_BICARBONATE      ("ammonium_bicarbonate",     454000L, IngredientCategory.ADDITIVE),
    MONOCALCIUM_PHOSPHATE     ("monocalcium_phosphate",    454000L, IngredientCategory.ADDITIVE),
    SODIUM_ACID_PYROPHOSPHATE ("sodium_acid_pyrophosphate",454000L, IngredientCategory.ADDITIVE),
    SORBIC_ACID               ("sorbic_acid",              454000L, IngredientCategory.ADDITIVE),
    ACETIC_ACID               ("acetic_acid",              454000L, IngredientCategory.ADDITIVE),
    SODIUM_DIACETATE          ("sodium_diacetate",         454000L, IngredientCategory.ADDITIVE);
    //solid maybe on some of these ingredients.

    private final String id;
    private final long unitMg;
    private final IngredientCategory category;

    BakeryAdditiveType(String id, long unitMg, IngredientCategory category) {
        this.id = id;
        this.unitMg = unitMg;
        this.category = category;
    }

    public String id() { return id; }
    public long unitMg() { return unitMg; }
    public double unitGrams() { return unitMg / 1000.0; }
    public IngredientCategory category() { return category; }

    public ResourceLocation rl() {
        return ResourceLocation.fromNamespaceAndPath("boulanger", id);
    }

    private static final Map<String, BakeryAdditiveType> BY_ID =
            Arrays.stream(values()).collect(Collectors.toUnmodifiableMap(BakeryAdditiveType::id, e -> e));

    public static Optional<BakeryAdditiveType> byId(String id) {
        return Optional.ofNullable(BY_ID.get(id));
    }

    public BakeryAdditiveComponent toComponent() {
        return new BakeryAdditiveComponent(id);
    }
}
