<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml" lang="uk">
<head>
    <meta charset="UTF-8"/>
    <title>Каталог книг</title>
    <style><#include "_style.ftlh"></style>
    <style>
        @page {
            @top-left {
                content: "Каталог книг · ${doc.generatedAt}";
                font-family: '${fontFamily}';
                font-size: 8pt;
                color: #666666;
            }
        }
    </style>
</head>
<body>
<h1>Каталог книг</h1>
<div class="muted">${doc.issuer}</div>

<table class="summary">
    <tr><td>Сформовано</td><td>${doc.generatedAt} (${doc.timeZone})</td></tr>
    <tr><td>Користувач</td><td>${doc.generatedBy}</td></tr>
    <tr><td>Книг у звіті</td><td>${doc.totalBooks} (ліміт PDF — ${doc.maxRows})</td></tr>
    <tr><td>Примірників разом</td><td>${doc.totalCopies}</td></tr>
</table>

<table class="lines">
    <thead>
    <tr>
        <th class="num">№</th>
        <th>Назва</th>
        <th>Автор</th>
        <th>ISBN</th>
        <th class="num">Рік</th>
        <th class="num">Примірн.</th>
        <th class="num">Ціна, грн</th>
    </tr>
    </thead>
    <tbody>
    <#list doc.rows as row>
    <tr class="${row?item_parity}">
        <td class="num">${row.no}</td>
        <td>${row.title}</td>
        <td>${row.author}</td>
        <td>${row.isbn}</td>
        <td class="num">${row.year}</td>
        <td class="num">${row.copies}</td>
        <td class="num">${row.price}</td>
    </tr>
    </#list>
    </tbody>
</table>
</body>
</html>
