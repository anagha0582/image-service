# Image Processing Service

A RESTful backend application built using **Java and Spring Boot** that allows users to upload and manage images through HTTP APIs.

## Tech Stack

- **Language:** Java
- **Framework:** Spring Boot
- **Build Tool:** Maven
- **Database:** PostgreSQL
- **Frontend:** React (if applicable)

## Features

- Upload images through REST APIs.
- Handle multipart file uploads.
- Store and manage image files.
- Retrieve uploaded images.
- Validate uploaded files and handle errors.

## Project Structure

```text
image-service/
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── ...
│   │   └── resources/
│   │       └── application.properties
│   └── test/
├── pom.xml
└── README.md
```

## Getting Started

### Prerequisites

- Java JDK
- Maven
- PostgreSQL

### Run the Application

1. Clone the repository:

```bash
git clone https://github.com/anagha0582/image-service.git
```

2. Navigate to the project directory:

```bash
cd image-service
```

3. Configure your database connection in `application.properties`.

4. Start the application:

```bash
./mvnw spring-boot:run
```

The application will start at:

```text
http://localhost:8080
```

## API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | `/images` | Upload an image |
| GET | `/images/{id}` | Retrieve an image |

## Future Enhancements

- Image resizing and compression.
- Cloud-based image storage.
- Image metadata extraction.
- Improved validation and security.

## Project URL: https://github.com/anagha0582/image-service

## Author

**Anagha S Menon**
