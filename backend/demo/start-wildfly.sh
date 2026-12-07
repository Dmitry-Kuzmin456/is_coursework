#!/bin/sh
set -eu


/opt/jboss/wildfly/bin/jboss-cli.sh --file=/opt/remkomstroy/setup.cli
exec /opt/jboss/wildfly/bin/standalone.sh -b 0.0.0.0
