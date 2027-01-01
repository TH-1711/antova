package vn.antova.company.service;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.security.CurrentUser;
import vn.antova.company.dto.CapabilityFileContent;
import vn.antova.company.dto.CapabilityFileResponse;
import vn.antova.company.entity.CapabilityFile;
import vn.antova.company.logic.CapabilityFileLogic;

@Service
@Transactional
public class CapabilityFileService {

    private final CapabilityFileLogic fileLogic;

    public CapabilityFileService(CapabilityFileLogic fileLogic) {
        this.fileLogic = fileLogic;
    }

    @Transactional(readOnly = true)
    public List<CapabilityFileResponse> list(CurrentUser user) {
        return fileLogic.list(user.companyId());
    }

    public CapabilityFileResponse upload(CurrentUser user, String fileName, byte[] content) {
        return toResponse(fileLogic.add(user.companyId(), user.userId(), fileName, content));
    }

    @Transactional(readOnly = true)
    public CapabilityFileContent download(CurrentUser user, UUID id) {
        var file = fileLogic.get(user.companyId(), id);
        return new CapabilityFileContent(file.getFileName(), file.getContentType(), file.getContent());
    }

    @Transactional(readOnly = true)
    public byte[] pdfContent(CurrentUser user, UUID id) {
        return fileLogic.getPdf(user.companyId(), id).getContent();
    }

    public void delete(CurrentUser user, UUID id) {
        fileLogic.delete(user.companyId(), id);
    }

    private static CapabilityFileResponse toResponse(CapabilityFile f) {
        return new CapabilityFileResponse(
                f.getId(), f.getFileName(), f.getContentType(), f.getSizeBytes(), f.getUploadedAt());
    }
}
