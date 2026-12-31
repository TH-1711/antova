from typing import Annotated

from fastapi import APIRouter, Depends, Request
from fastapi.responses import JSONResponse

from app.clients.smart_reader import SmartReaderClient
from app.model.document import DocumentError, DocumentPages
from app.service.document_service import MAX_BYTES, read_pdf

router = APIRouter(prefix="/v1/documents", tags=["documents"])
PDF_BODY = {"requestBody": {
    "required": True, "content": {"application/pdf": {"schema": {"type": "string", "format": "binary"}}},
}}


async def pdf_body(request: Request) -> bytes:
    """The raw body, kept in memory only. Stops receiving as soon as the file is too large."""
    content = bytearray()
    async for chunk in request.stream():
        content += chunk
        if len(content) > MAX_BYTES:
            break
    return bytes(content)


def get_smart_reader(request: Request) -> SmartReaderClient | None:
    """None when no VNPT keys are set."""
    return request.app.state.smart_reader


@router.post("/pages", response_model=DocumentPages, openapi_extra=PDF_BODY)
def create_pages(
    content: Annotated[bytes, Depends(pdf_body)],
    smart_reader: Annotated[SmartReaderClient | None, Depends(get_smart_reader)],
) -> DocumentPages | JSONResponse:
    try:
        return read_pdf(content, smart_reader)
    except DocumentError as error:
        return JSONResponse({"detail": error.message, "code": error.code}, status_code=error.status)
