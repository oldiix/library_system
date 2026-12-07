package com.example.library_system.document;

import com.example.library_system.entity.BookOrder;
import com.example.library_system.service.OrderService;
import com.example.library_system.web.AuthenticatedUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;

@Service
public class InvoiceService {

    private static final Logger log = LoggerFactory.getLogger(InvoiceService.class);

    private final OrderService orderService;
    private final InvoiceViewAssembler assembler;
    private final PdfRenderer renderer;
    private final ReportProperties properties;
    private final Clock clock;

    public InvoiceService(OrderService orderService, InvoiceViewAssembler assembler, PdfRenderer renderer,
                          ReportProperties properties, Clock clock) {
        this.orderService = orderService;
        this.assembler = assembler;
        this.renderer = renderer;
        this.properties = properties;
        this.clock = clock;
    }

    public PdfDocument invoice(Long orderId, AuthenticatedUser user) {
        BookOrder order = orderService.getAccessibleOrder(orderId, user);
        InvoiceView view = assembler.assemble(order);
        byte[] pdf = renderer.render(properties.invoiceTemplate(), view);
        log.info("Invoice {} for order {} issued to {} ({} bytes)", view.number(), orderId, user.username(), pdf.length);
        return PdfDocument.generated(view.number() + ".pdf", pdf, clock.instant());
    }
}
