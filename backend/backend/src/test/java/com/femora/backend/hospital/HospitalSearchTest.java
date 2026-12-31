package com.femora.backend.hospital;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HospitalSearchTest {
    @Test void preferCityForBareNameButRespectExplicitDistrict() {
        var district = java.util.Map.<String,Object>of("name","Junagadh","addresstype","county");
        var city = java.util.Map.<String,Object>of("name","Junagadh","addresstype","city");
        var rows = List.of(district, city);
        assertEquals(city, OsmClient.choosePlace(rows, "junagadh"));
        assertEquals(district, OsmClient.choosePlace(rows, "Junagadh district"));
    }
    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="liveMap", matches="true")
    void nadiadLiveSearch() {
        var osm = new OsmClient("Femora academic map check", "in", new GeoapifyClient(""));
        var result = new HospitalController(mock(HospitalRepository.class),osm).list(null,22.6939,72.8616,false);
        var response = (HospitalController.SearchResponse)result.getBody();
        System.out.println("Nadiad results " + response.results().size() + ", matches "
                + response.results().stream().filter(HospitalController.HospitalView::womenHealthMatch).count()
                + ", notice " + response.notice());
        assertFalse(response.results().isEmpty());
    }
    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="liveMap", matches="true")
    void nadiadPharmacies() {
        var osm = new OsmClient("Femora academic map check", "in", new GeoapifyClient(""));
        var response = new HospitalController(mock(HospitalRepository.class),osm).list(null,22.6939,72.8616,true);
        assertEquals(200,response.getStatusCode().value());
        var results = ((HospitalController.SearchResponse)response.getBody()).results();
        System.out.println("Nadiad pharmacies " + results.size());
        assertFalse(results.isEmpty());
        assertTrue(results.stream().allMatch(f -> "Pharmacy".equals(f.type())));
    }

    @Test void pharmacySearch() {
        var repo = mock(HospitalRepository.class);
        var osm = mock(OsmClient.class);
        var near = facility("Local","Pharmacy",22.71);
        var far = facility("Maternity Pharmacy","Pharmacy",22.81);
        when(osm.nearby(22.7,72.86,10000,true)).thenReturn(List.of(near));
        when(osm.nearby(22.7,72.86,30000,true)).thenReturn(List.of(far,near));
        var response = new HospitalController(repo,osm).list(null,22.7,72.86,true);
        var results = ((HospitalController.SearchResponse)response.getBody()).results();
        assertEquals(List.of("Local","Maternity Pharmacy"), results.stream().map(HospitalController.HospitalView::name).toList());
        verifyNoInteractions(repo);
    }

    private OsmClient.Facility facility(String name, String type, double lat) {
        return new OsmClient.Facility(name,type,null,null,null,null,null,null,null,lat,72.86);
    }

    @Test void oneMaternityMatchDoesNotHideOtherHospitals() {
        var maternity = facility("Maternity hospital","Hospital",22.71);
        var general = facility("City hospital","Hospital",22.70);
        var clinic = facility("મહિલા clinic","Clinic",22.72);
        var other = facility("Dental","Clinic",22.71);
        var nearby = WomenHealthFilter.apply(List.of(general,maternity,other));
        assertEquals(List.of(general,maternity),nearby);
        var osm = mock(OsmClient.class);
        when(osm.nearby(22.7,72.86,10000,false)).thenReturn(nearby);
        when(osm.nearby(22.7,72.86,30000,false)).thenReturn(WomenHealthFilter.apply(List.of(maternity,clinic)));
        var response = new HospitalController(mock(HospitalRepository.class),osm).list(null,22.7,72.86,false);
        var results = ((HospitalController.SearchResponse)response.getBody()).results();
        assertEquals(List.of(maternity.name(),clinic.name(),general.name()),
            results.stream().map(HospitalController.HospitalView::name).toList());
        assertFalse(results.get(2).womenHealthMatch());
    }
}
