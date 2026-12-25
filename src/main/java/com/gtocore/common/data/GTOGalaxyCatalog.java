package com.gtocore.common.data;

import com.gtolib.api.data.Dimension;
import com.gtolib.api.data.Galaxy;
import com.gtolib.api.galaxy.GalaxyCatalog;

public final class GTOGalaxyCatalog {

    public static final GalaxyCatalog CATALOG = SolarSystemDefinitions.create(
            Galaxy.SOLAR.getSolarSystem(), Dimension.OVERWORLD.getLocation(), Dimension.MOON.getLocation());

    private GTOGalaxyCatalog() {}

    public static void init() {}
}
