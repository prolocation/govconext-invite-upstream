#!/usr/bin/env bash

IMAGENAME="ghcr.io/openconext/openconext-invite/invitewelcome"
VERSION=1.2.4

mvn clean install
docker build --tag ${IMAGENAME}:${VERSION} -f docker/Dockerfile .

# Push to registry
docker tag ${IMAGENAME}:${VERSION} $(hostname -f)/${IMAGENAME}:${VERSION}
docker push $(hostname -f)/${IMAGENAME}:${VERSION}
