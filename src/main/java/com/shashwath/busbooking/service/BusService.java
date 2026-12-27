package com.shashwath.busbooking.service;

import com.shashwath.busbooking.dto.BusResponse;
import com.shashwath.busbooking.dto.CreateBusRequest;
import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.exception.ConflictException;
import com.shashwath.busbooking.repository.BusRepository;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BusService {

    private static final String DUPLICATE_MESSAGE = "A bus with this registration number already exists";

    private final BusRepository busRepository;

    public BusService(BusRepository busRepository) {
        this.busRepository = busRepository;
    }

    @Transactional
    public BusResponse create(CreateBusRequest request) {
        if (busRepository.existsByRegistrationNumber(request.registrationNumber())) {
            throw new ConflictException(DUPLICATE_MESSAGE);
        }
        Bus bus = new Bus(request.registrationNumber(), request.name(), request.seatRows());
        try {
            return BusResponse.from(busRepository.saveAndFlush(bus));
        } catch (DataIntegrityViolationException ex) {
            // Two requests at the same moment can both pass the check, and then the unique constraint decides.
            throw new ConflictException(DUPLICATE_MESSAGE);
        }
    }

    @Transactional(readOnly = true)
    public List<BusResponse> list() {
        return busRepository.findAll(Sort.by("id")).stream()
                .map(BusResponse::from)
                .toList();
    }
}
