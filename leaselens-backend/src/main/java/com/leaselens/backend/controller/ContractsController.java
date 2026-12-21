package com.leaselens.backend.controller;

import com.leaselens.backend.dto.ContractDetailResponseDto;
import com.leaselens.backend.dto.ContractPageLookupResponseDto;
import com.leaselens.backend.dto.ContractsPageResponseDto;
import com.leaselens.backend.service.ContractsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/contracts")
public class ContractsController {
    private final ContractsService contractsService;

    public ContractsController(ContractsService contractsService) {
        this.contractsService = contractsService;
    }

    @GetMapping
    public ContractsPageResponseDto findContracts(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(required = false) Integer propertyId,
            @RequestParam(defaultValue = "ALL") String termLength,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String sort) {
        return contractsService.findContracts(search, status, propertyId, termLength, page, size, sort);
    }

    @GetMapping("/{id}/page")
    public ContractPageLookupResponseDto findContractPage(
            @PathVariable Integer id,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(required = false) Integer propertyId,
            @RequestParam(defaultValue = "ALL") String termLength,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String sort) {
        return new ContractPageLookupResponseDto(
                contractsService.findContractPage(id, search, status, propertyId, termLength, size, sort));
    }

    @GetMapping("/{id}")
    public ContractDetailResponseDto findContract(@PathVariable Integer id) {
        return contractsService.findContract(id);
    }
}
