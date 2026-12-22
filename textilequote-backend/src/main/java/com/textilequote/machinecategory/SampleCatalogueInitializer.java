package com.textilequote.machinecategory;

import com.textilequote.company.Company;
import com.textilequote.company.CompanyInitializer;
import com.textilequote.specification.SpecificationField.Type;
import com.textilequote.specification.SpecificationFieldService;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Creates the initial sample machine categories (and example specification fields for the main
 * ones) for a newly registered company. They are ordinary, editable configuration records.
 */
@Component
public class SampleCatalogueInitializer implements CompanyInitializer {

    private final MachineCategoryService categoryService;
    private final SpecificationFieldService fieldService;

    public SampleCatalogueInitializer(MachineCategoryService categoryService, SpecificationFieldService fieldService) {
        this.categoryService = categoryService;
        this.fieldService = fieldService;
    }

    @Override
    public void initialize(Company company) {
        Long cid = company.getId();
        MachineCategory knitting = categoryService.seed(cid, "KNITTING", "Knitting Machines", 10);
        fieldService.seed(cid, knitting.getId(), 10, "diameter", "Diameter", Type.DECIMAL, "inch", true, null);
        fieldService.seed(cid, knitting.getId(), 20, "gauge", "Gauge", Type.TEXT, "G", true, null);
        fieldService.seed(cid, knitting.getId(), 30, "feeders", "Feeders", Type.NUMBER, null, false, null);
        fieldService.seed(cid, knitting.getId(), 40, "needles", "Number of needles", Type.NUMBER, null, false, null);
        fieldService.seed(cid, knitting.getId(), 50, "speed", "Machine speed", Type.NUMBER, "RPM", false, null);
        fieldService.seed(cid, knitting.getId(), 60, "power", "Power", Type.DECIMAL, "kW", false, null);
        fieldService.seed(cid, knitting.getId(), 70, "fabric_type", "Fabric type", Type.DROPDOWN, null, false,
                List.of("Single jersey", "Double jersey", "Rib", "Interlock", "Fleece", "Jacquard"));

        MachineCategory weaving = categoryService.seed(cid, "WEAVING", "Weaving Machines", 20);
        fieldService.seed(cid, weaving.getId(), 10, "working_width", "Working width", Type.DECIMAL, "cm", true, null);
        fieldService.seed(cid, weaving.getId(), 20, "weft_insertion", "Weft insertion system", Type.DROPDOWN, null,
                false, List.of("Air jet", "Water jet", "Rapier", "Projectile"));
        fieldService.seed(cid, weaving.getId(), 30, "shafts", "Number of shafts", Type.NUMBER, null, false, null);
        fieldService.seed(cid, weaving.getId(), 40, "speed", "Speed", Type.NUMBER, "RPM", false, null);
        fieldService.seed(cid, weaving.getId(), 50, "fabric_compatibility", "Fabric compatibility", Type.TEXTAREA,
                null, false, null);

        MachineCategory embroidery = categoryService.seed(cid, "EMBROIDERY", "Embroidery Machines", 30);
        fieldService.seed(cid, embroidery.getId(), 10, "heads", "Number of heads", Type.NUMBER, null, true, null);
        fieldService.seed(cid, embroidery.getId(), 20, "needles", "Number of needles", Type.NUMBER, null, false, null);
        fieldService.seed(cid, embroidery.getId(), 30, "stitch_speed", "Stitch speed", Type.NUMBER, "SPM", false, null);
        fieldService.seed(cid, embroidery.getId(), 40, "embroidery_area", "Embroidery area", Type.TEXT, "mm", false, null);
        fieldService.seed(cid, embroidery.getId(), 50, "file_formats", "Supported file formats", Type.TEXT, null,
                false, null);

        categoryService.seed(cid, "SPINNING", "Spinning Machines", 40);
        categoryService.seed(cid, "WINDING", "Winding Machines", 50);
        categoryService.seed(cid, "DYEING", "Dyeing Machines", 60);
        categoryService.seed(cid, "PRINTING", "Printing Machines", 70);
        categoryService.seed(cid, "PROCESSING", "Processing Machines", 80);
        categoryService.seed(cid, "OTHER", "Other Textile Machinery", 90);
    }
}
