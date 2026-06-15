package com.bloodlink.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GeoUtilsTest {

    @Test
    void haversineMatchesKnownDistance() {
        // Bhubaneswar (20.296, 85.824) → Cuttack (20.462, 85.883) ≈ 19 km
        double d = GeoUtils.distanceKm(20.296, 85.824, 20.462, 85.883);
        assertThat(d).isBetween(15.0, 25.0);
    }

    @Test
    void zeroDistanceForSamePoint() {
        assertThat(GeoUtils.distanceKm(20.0, 85.0, 20.0, 85.0)).isCloseTo(0.0, org.assertj.core.data.Offset.offset(1e-6));
    }

    @Test
    void boundingBoxBracketsThePoint() {
        double lat = 20.29, lng = 85.84, radius = 25;
        double[] box = GeoUtils.boundingBox(lat, lng, radius);
        assertThat(box[0]).isLessThan(lat);   // minLat
        assertThat(box[1]).isGreaterThan(lat); // maxLat
        assertThat(box[2]).isLessThan(lng);   // minLng
        assertThat(box[3]).isGreaterThan(lng); // maxLng
        // a point on the far edge of the box is within ~radius (sanity)
        double edge = GeoUtils.distanceKm(lat, lng, box[1], lng);
        assertThat(edge).isBetween(20.0, 35.0);
    }
}
