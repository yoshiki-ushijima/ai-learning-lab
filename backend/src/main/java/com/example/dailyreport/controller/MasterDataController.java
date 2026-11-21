package com.example.dailyreport.controller;

import com.example.dailyreport.api.ApiDtos.MasterDataResponse;
import com.example.dailyreport.service.MasterDataService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/master-data")
public class MasterDataController {

    private final MasterDataService masterDataService;

    public MasterDataController(MasterDataService masterDataService) {
        this.masterDataService = masterDataService;
    }

    @GetMapping
    public MasterDataResponse getMasterData() {
        return masterDataService.getMasterData();
    }
}
