<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml" lang="uk">
<head>
    <meta charset="UTF-8"/>
    <title>Рахунок ${doc.number}</title>
    <style><#include "_style.ftlh"></style>
</head>
<body>
<table class="header">
    <tr>
        <td>
            <h1>Рахунок № ${doc.number}</h1>
            <div class="muted">до замовлення № ${doc.orderNumber}</div>
        </td>
        <td class="right">
            <strong>${doc.issuer}</strong><br/>
            <span class="muted">Дата замовлення: ${doc.orderedAt}</span><br/>
            <span class="muted">Часова зона: ${doc.timeZone}</span>
        </td>
    </tr>
</table>

<table class="parties">
    <tr>
        <td><span class="label">Покупець</span><br/>${doc.customer}</td>
        <td><span class="label">Валюта</span><br/>${doc.currency}</td>
    </tr>
</table>

<table class="lines">
    <thead>
    <tr>
        <th class="num">№</th>
        <th>Книга</th>
        <th>ISBN</th>
        <th class="num">Ціна</th>
        <th class="num">К-сть</th>
        <th class="num">Сума</th>
    </tr>
    </thead>
    <tbody>
    <#list doc.lines as line>
    <tr class="${line?item_parity}">
        <td class="num">${line.no}</td>
        <td>${line.title}<br/><span class="muted">${line.author}</span></td>
        <td>${line.isbn}</td>
        <td class="num">${line.unitPrice}</td>
        <td class="num">${line.quantity}</td>
        <td class="num">${line.lineTotal}</td>
    </tr>
    </#list>
    </tbody>
</table>

<table class="totals">
    <tr><td>Разом примірників</td><td class="num">${doc.totalQuantity}</td></tr>
    <tr><td>Сума без знижки</td><td class="num">${doc.subtotal}</td></tr>
    <#if doc.hasDiscount>
    <tr><td>Знижка ${doc.discountPercent}% (${doc.discountRule})</td><td class="num">−${doc.discountAmount}</td></tr>
    </#if>
    <tr class="grand"><td>До сплати, ${doc.currency}</td><td class="num">${doc.total}</td></tr>
</table>

<p class="footer">Документ сформовано ${doc.issuedAt} (${doc.timeZone}). Ціни й назви зафіксовано на момент замовлення.</p>
</body>
</html>
