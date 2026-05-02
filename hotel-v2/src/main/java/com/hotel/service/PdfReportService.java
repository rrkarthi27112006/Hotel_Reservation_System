package com.hotel.service;

import com.hotel.model.Booking;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class PdfReportService {

    public byte[] generateBookingBillPdf(Booking booking) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document();
            PdfWriter.getInstance(document, out);
            document.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20);
            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);
            Font normalFont = FontFactory.getFont(FontFactory.HELVETICA, 12);

            Paragraph title = new Paragraph("Grand Hotel - Booking Bill", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(20);
            document.add(title);

            document.add(new Paragraph("Booking ID: " + booking.getId(), normalFont));
            document.add(new Paragraph("Customer: " + booking.getUser().getName(), normalFont));
            document.add(new Paragraph("Room: " + booking.getRoom().getRoomNumber() + " (" + booking.getRoom().getType() + ")", normalFont));
            document.add(new Paragraph("Check-In: " + booking.getPlannedCheckIn().toString(), normalFont));
            document.add(new Paragraph("Check-Out: " + booking.getPlannedCheckOut().toString(), normalFont));
            document.add(new Paragraph("Payment Status: " + booking.getPaymentStatus(), normalFont));
            document.add(Chunk.NEWLINE);

            PdfPTable table = new PdfPTable(2);
            table.setWidthPercentage(100);
            table.addCell(new PdfPCell(new Phrase("Description", headerFont)));
            table.addCell(new PdfPCell(new Phrase("Amount (INR)", headerFont)));

            table.addCell(new Phrase("Base Room Charges", normalFont));
            table.addCell(new Phrase(String.valueOf(booking.getTotalAmount()), normalFont));

            if (booking.getLateCheckoutCharge() > 0) {
                table.addCell(new Phrase("Late Checkout Charges", normalFont));
                table.addCell(new Phrase(String.valueOf(booking.getLateCheckoutCharge()), normalFont));
            }
            if (booking.getCancellationFee() > 0) {
                table.addCell(new Phrase("Cancellation Fee", normalFont));
                table.addCell(new Phrase(String.valueOf(booking.getCancellationFee()), normalFont));
            }

            table.addCell(new PdfPCell(new Phrase("Grand Total", headerFont)));
            table.addCell(new PdfPCell(new Phrase(String.valueOf(booking.getGrandTotal()), headerFont)));

            table.addCell(new Phrase("Amount Paid", normalFont));
            table.addCell(new Phrase(String.valueOf(booking.getAmountPaid()), normalFont));

            table.addCell(new PdfPCell(new Phrase("Balance Due", headerFont)));
            table.addCell(new PdfPCell(new Phrase(String.valueOf(booking.getBalanceDue()), headerFont)));

            document.add(table);
            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public byte[] generateAllBookingsReportPdf(List<Booking> bookings) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4.rotate());
            PdfWriter.getInstance(document, out);
            document.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
            Paragraph title = new Paragraph("Grand Hotel - All Bookings Report", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(20);
            document.add(title);

            PdfPTable table = new PdfPTable(7);
            table.setWidthPercentage(100);
            String[] headers = {"ID", "Customer", "Room", "Check-In", "Check-Out", "Status", "Total Paid"};
            for (String header : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(header, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10)));
                table.addCell(cell);
            }

            Font rowFont = FontFactory.getFont(FontFactory.HELVETICA, 10);
            for (Booking b : bookings) {
                table.addCell(new Phrase(String.valueOf(b.getId()), rowFont));
                table.addCell(new Phrase(b.getUser().getName(), rowFont));
                table.addCell(new Phrase(b.getRoom().getRoomNumber(), rowFont));
                table.addCell(new Phrase(b.getPlannedCheckIn().toString(), rowFont));
                table.addCell(new Phrase(b.getPlannedCheckOut().toString(), rowFont));
                table.addCell(new Phrase(b.getStatus(), rowFont));
                table.addCell(new Phrase(String.valueOf(b.getAmountPaid()), rowFont));
            }

            document.add(table);
            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
}
