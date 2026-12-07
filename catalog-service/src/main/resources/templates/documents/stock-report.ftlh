<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml" lang="uk">
<head>
    <meta charset="UTF-8"/>
    <title>Звіт про залишки ${doc.documentNumber}</title>
    <style><#include "_style.ftlh"></style>
</head>
<body>
<table class="header">
    <tr>
        <td>
            <h1>Звіт про залишки</h1>
            <div class="muted">Документ № ${doc.documentNumber}</div>
        </td>
        <td class="right"><strong>${doc.issuer}</strong></td>
    </tr>
</table>

<table class="summary">
    <tr><td>Назва звіту</td><td>${doc.reportName}</td></tr>
    <tr><td>Дата звіту</td><td>${doc.reportDate}</td></tr>
    <tr><td>Поріг залишку</td><td>не більше ${doc.threshold} примірників</td></tr>
    <tr><td>Книг із низьким залишком</td><td>${doc.booksCount}</td></tr>
    <tr><td>Дані звіту зібрано</td><td>${doc.reportGeneratedAt}</td></tr>
</table>

<table class="lines">
    <thead>
    <tr><th class="num">№</th><th>Книга</th></tr>
    </thead>
    <tbody>
    <#list doc.titles as title>
    <tr class="${title?item_parity}"><td class="num">${title?counter}</td><td>${title}</td></tr>
    <#else>
    <tr><td class="num">—</td><td>Книг із низьким залишком немає</td></tr>
    </#list>
    </tbody>
</table>

<p class="footer">Документ видано ${doc.documentIssuedAt} (${doc.timeZone}) користувачу ${doc.issuedBy}.
    Повторні запити повертають цей самий збережений файл.</p>
</body>
</html>
