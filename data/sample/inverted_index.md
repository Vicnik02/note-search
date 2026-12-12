# Inverted Index Notes

## What is an inverted index

An inverted index maps each term to the list of documents containing that term.
It is the core data structure behind every modern search engine, including Lucene,
Elasticsearch, and Google.

A naive forward index maps document -> words. The inverted variant flips the
mapping: word -> documents. This makes "find all documents containing word X"
an O(1) lookup instead of an O(N) scan.

## TF-IDF Scoring

TF stands for term frequency: how often a term appears in a document.
IDF stands for inverse document frequency: rare terms are weighted higher.

The classic formula is:
    score(d, q) = sum over t in q of  tf(t, d) * log(N / df(t))

Where N is the total number of documents and df(t) is the number of documents
containing term t.

## Why bigram for Chinese

Chinese has no whitespace between words. A simple workable strategy is bigram:
slide a window of size 2 over the text. "机器学习" becomes "机器", "器学", "学习".
Recall is high. Precision suffers from spurious bigrams like "器学", but for a
小规模 personal note search engine the impact is negligible.
