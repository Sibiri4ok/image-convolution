.PHONY: help build clean-all test test-conv test-kernel test-matrix test-pipeline benchmark run-example run-batch run-file format

GRADLE=./gradlew

help:
	@echo "Image Convolution Project - Available commands:"
	@echo ""
	@echo "Build:"
	@echo "  make build          - Build project"
	@echo "  make clean-all      - Clean all"
	@echo ""
	@echo "Testing:"
	@echo "  make test           - Run all tests"
	@echo "  make test-conv      - Run convolution tests"
	@echo "  make test-kernel    - Run kernel tests"
	@echo "  make test-matrix    - Run matrix tests"
	@echo "  make test-pipeline  - Run pipeline tests"
	@echo ""
	@echo "Benchmarks:"
	@echo "  make benchmark      - Run performance benchmark"
	@echo ""
	@echo "Run application:"
	@echo "  make run-example    - Run with example (cat.bmp + boxBlur)"
	@echo "  make run-batch      - Process all images in folder"
	@echo "  make run-file FILE=... FILTER=... - Process specific file"
	@echo ""
	@echo "Formatting:"
	@echo "  make format         - Format code (ktlint)"
	@echo ""
	@echo "Examples:"
	@echo "  make build && make test && make benchmark"
	@echo "  make run-example"

build:
	@echo "Building project..."
	$(GRADLE) build
	@echo "Build completed"

clean-all:
	@echo "Cleaning all..."
	$(GRADLE) clean
	rm -f benchmark_results.csv
	rm -f output_image
	@echo "Clean completed"

test:
	@echo "Running all tests..."
	$(GRADLE) test
	@echo "Tests completed"

test-conv:
	@echo "Running convolution tests..."
	$(GRADLE) test --tests "*TestConvolution*"
	@echo "Convolution tests completed"

test-kernel:
	@echo "Running kernel tests..."
	$(GRADLE) test --tests "*TestKernel*"
	@echo "Kernel tests completed"

test-matrix:
	@echo "Running matrix tests..."
	$(GRADLE) test --tests "*TestMatrix*"
	@echo "Matrix tests completed"

test-pipeline:
	@echo "Running pipeline tests..."
	$(GRADLE) test --tests "*TestPipeline*"
	@echo "Pipeline tests completed"

benchmark:
	@echo "Running performance benchmark..."
	$(GRADLE) simpleBenchmark
	@echo "Benchmark completed"

run-example:
	@echo "Running with example (cat.bmp + boxBlur)..."
	$(GRADLE) run --args="app/src/main/images/cat.bmp boxBlur"
	@echo "Processing completed, result: output_image"

run-batch:
	@echo "Processing all images in folder..."
	$(GRADLE) run --args="app/src/main/images boxBlur"
	@echo "Processing completed, results: output_images/"

run-file:
	@if [ -z "$(FILE)" ] || [ -z "$(FILTER)" ]; then \
		echo "Error: FILE and FILTER required"; \
		echo "Usage: make run-file FILE=path/to/image.bmp FILTER=boxBlur"; \
		exit 1; \
	fi
	@echo "Processing file $(FILE) with filter $(FILTER)..."
	$(GRADLE) run --args="$(FILE) $(FILTER)"
	@echo "Processing completed"

format:
	@echo "Formatting code..."
	$(GRADLE) ktlintFormat
	@echo "Formatting completed"

.DEFAULT_GOAL := help

