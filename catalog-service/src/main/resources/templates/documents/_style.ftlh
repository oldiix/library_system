@page {
    size: A4;
    margin: 18mm 15mm 20mm 15mm;
    @bottom-center {
        content: "Сторінка " counter(page) " з " counter(pages);
        font-family: '${fontFamily}';
        font-size: 8pt;
        color: #666666;
    }
}
body { font-family: '${fontFamily}', sans-serif; font-size: 10pt; color: #222222; }
h1 { font-size: 18pt; margin: 0 0 2mm 0; }
table { width: 100%; border-collapse: collapse; }
.header td { vertical-align: top; }
.right { text-align: right; }
.muted { color: #666666; font-size: 8.5pt; }
.label { color: #666666; font-size: 8pt; text-transform: uppercase; }
.parties { margin: 6mm 0 4mm 0; }
.parties td { padding: 2mm 0; width: 50%; vertical-align: top; }
.lines { -fs-table-paginate: paginate; }
.lines thead { display: table-header-group; }
.lines th { background-color: #2f4b7c; color: #ffffff; padding: 2mm; text-align: left; font-weight: bold; font-size: 9pt; }
.lines td { padding: 1.8mm 2mm; border-bottom: 0.5pt solid #dddddd; vertical-align: top; }
.lines tr { page-break-inside: avoid; }
.lines tr.even td { background-color: #f4f6fa; }
.num { text-align: right; white-space: nowrap; }
.lines th.num { text-align: right; }
.totals { width: 50%; margin: 5mm 0 0 auto; }
.totals td { padding: 1.5mm 2mm; }
.totals .grand td { font-weight: bold; font-size: 12pt; border-top: 1pt solid #222222; }
.summary { margin: 4mm 0; }
.summary td { padding: 1mm 0; }
.footer { margin-top: 10mm; color: #666666; font-size: 8pt; }
