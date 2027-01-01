package vn.antova.forecast.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.forecast.dto.TenderImportRequest;
import vn.antova.forecast.dto.TenderImportResponse;
import vn.antova.forecast.logic.TenderImportLogic;

@Service
@Transactional
public class TenderImportService {

    private final TenderImportLogic tenderImportLogic;

    public TenderImportService(TenderImportLogic tenderImportLogic) {
        this.tenderImportLogic = tenderImportLogic;
    }

    public TenderImportResponse importAll(List<TenderImportRequest.Item> items) {
        return tenderImportLogic.importAll(items);
    }
}
