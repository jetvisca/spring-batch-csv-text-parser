# spring-batch-csv-text-parser
Spring Batch App for processing CSV and TXT files

2 endpoints are here
1. Upload file
2. Download file

Flow should be:
1. Endpoint is called
2. System will save to File and by memory using ConcurrentHashMap
3. File Entity or Record will be saved to H2, tagging it as "PROCESSED" status
4. Endpoint should send the response which is the ID of the saved File -- Using Async
5. File will be parsed via Spring Batch
6. After the file is processed, the record will be updated to "FINISHED" status

   NOTE: These endpoints should have different returns according
   to what is the status of the file or availability also if any error was encountered



