package io.github.wayyllon.renewableminerals.block;

/** Why the Geocycler is (not) working. Synced to the client as its ordinal. */
public enum GeocyclerStatus {
    RUNNING("running"),
    NO_INPUT("no_input"),
    NO_RECIPE("no_recipe"),
    SELECT_RECIPE("select_recipe"),
    NO_ADDITIVE("no_additive"),
    NO_FUEL("no_fuel"),
    OUTPUT_BLOCKED("output_blocked"),
    BYPRODUCT_BLOCKED("byproduct_blocked");

    private final String key;

    GeocyclerStatus(String key) {
        this.key = key;
    }

    public String translationKey() {
        return "container.renewable_minerals.geocycler.status." + this.key;
    }

    public boolean isStalled() {
        return this != RUNNING && this != NO_INPUT;
    }

    public static GeocyclerStatus byId(int id) {
        GeocyclerStatus[] values = values();
        return id >= 0 && id < values.length ? values[id] : NO_INPUT;
    }
}
