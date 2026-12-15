package com.aed.sortie.service;

import com.aed.sortie.entity.FlightSortieEntity;
import com.aed.sortie.mapper.FlightSortieMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class SortieDomainService {
    private final FlightSortieMapper flightSortieMapper;

    public SortieDomainService(FlightSortieMapper flightSortieMapper) {
        this.flightSortieMapper = flightSortieMapper;
    }

    public List<FlightSortieEntity> listSorties() {
        return flightSortieMapper.selectList(null);
    }

    public FlightSortieEntity createSortie(FlightSortieEntity sortie) {
        if (sortie.getSortieUid() == null || sortie.getSortieUid().isBlank()) {
            sortie.setSortieUid("sortie-" + UUID.randomUUID().toString().replace("-", ""));
        }
        if (sortie.getStatus() == null || sortie.getStatus().isBlank()) {
            sortie.setStatus("ready");
        }
        if (sortie.getTotalFlightHours() == null) {
            sortie.setTotalFlightHours(0);
        }
        flightSortieMapper.insert(sortie);
        return sortie;
    }

    public FlightSortieEntity updateStatus(String id, String status) {
        FlightSortieEntity sortie = flightSortieMapper.selectById(id);
        if (sortie == null) {
            return null;
        }
        sortie.setStatus(status);
        flightSortieMapper.updateById(sortie);
        return sortie;
    }
}
