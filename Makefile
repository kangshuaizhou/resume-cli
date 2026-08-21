APP=resume-cli
JAR=target/$(APP).jar

.PHONY: build test run help mock-parse mock-extract mock-score mock-rank docker-build docker-run clean

build:
	mvn -DskipTests package

test:
	mvn test

run: build
	java -jar $(JAR) $(ARGS)

help: build
	java -jar $(JAR) --help

mock-parse: build
	java -jar $(JAR) parse ./examples/sample.pdf --mock

mock-extract: build
	java -jar $(JAR) extract ./examples/sample.pdf --mock --output ./examples/result.json

mock-score: build
	java -jar $(JAR) score ./examples/sample.pdf --jd ./examples/jd.txt --mock --output ./examples/score.json

mock-rank: build
	java -jar $(JAR) rank ./examples --jd ./examples/jd.txt --mock --format html --output ./examples/rank.html

docker-build:
	docker build -t $(APP):2.0.0 .

docker-run:
	docker run --rm -e OPENAI_API_KEY=$(OPENAI_API_KEY) $(APP):2.0.0 --help

clean:
	mvn clean
	rm -rf data/vector-cache/* data/metrics/*
